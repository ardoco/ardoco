/* Licensed under MIT 2026. */
package io.github.ardoco.core.neo4jschema;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.locks.ReentrantLock;

import org.eclipse.collections.api.map.sorted.ImmutableSortedMap;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.Banner;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.data.neo4j.core.Neo4jClient;

import edu.kit.kastel.mcse.ardoco.core.common.persistence.PersistenceHandler;
import edu.kit.kastel.mcse.ardoco.core.common.persistence.PersistenceHandlerProvider;
import edu.kit.kastel.mcse.ardoco.core.common.util.Environment;

/**
 * {@link PersistenceHandlerProvider} registered via {@code META-INF/services} so {@code PersistenceBridge} can
 * bootstrap Neo4j persistence via {@link java.util.ServiceLoader} without a compile-time dependency from the runner
 * modules to this one (this module already depends on {@code pipeline-tlr}/{@code pipeline-id}; a dependency the
 * other way would be a cycle).
 *
 * <h2>Connection settings</h2>
 * The uri, the username and the password are read from the configuration keys {@value #KEY_URI}, {@value #KEY_USERNAME} and
 * {@value #KEY_PASSWORD}, else from the environment variables {@value #ENV_URI}, {@value #ENV_USERNAME} and {@value #ENV_PASSWORD} (also read
 * from a {@code .env} file). A blank value counts as not set. The uri and the username have defaults ({@value #DEFAULT_URI},
 * {@value #DEFAULT_USERNAME}); the password is optional and has no default: without a password the connection uses no authentication, for a
 * Neo4j started with {@code NEO4J_AUTH=none}. The connection key holds the uri, the username and a SHA-256 digest of the password (or
 * {@value #NO_PASSWORD} without one); the location holds the uri and the username, never the password.
 *
 * <h2>Spring context lifecycle</h2>
 * Starting a Spring context costs seconds, so one is started on first use and reused across calls as long as the
 * connection settings (uri/username/password) do not change; if they do, the old context is closed and a new one
 * started. A JVM shutdown hook closes the context so it never outlives the process. All of this is synchronized: two
 * concurrent callers never start two contexts.
 *
 * <p>Note: this context sets {@code ardoco.persistence.neo4j.register-bridge=false}, so its {@link Neo4jBridgeActivator}
 * does not register the handler itself; {@code PersistenceBridge} registers it only after {@link #createHandler} has
 * verified the connection. Closing the context (re-bootstrap or JVM shutdown) clears the handler from the bridge.
 */
public final class Neo4jPersistenceHandlerProvider implements PersistenceHandlerProvider {
    private static final Logger LOGGER = LoggerFactory.getLogger(Neo4jPersistenceHandlerProvider.class);

    private static final String KEY_URI = "Neo4jPersistenceHandlerProvider::uri";
    private static final String KEY_USERNAME = "Neo4jPersistenceHandlerProvider::username";
    private static final String KEY_PASSWORD = "Neo4jPersistenceHandlerProvider::password";
    private static final String ENV_URI = "NEO4J_URI";
    private static final String ENV_USERNAME = "NEO4J_USERNAME";
    private static final String ENV_PASSWORD = "NEO4J_PASSWORD";

    /** Default Bolt URI. {@code 127.0.0.1}, not {@code localhost}: avoids IPv6 resolution trouble seen on Windows. */
    private static final String DEFAULT_URI = "bolt://127.0.0.1:7687";
    private static final String DEFAULT_USERNAME = "neo4j";

    /** Stands in for the password digest in the connection key when no password is set. */
    private static final String NO_PASSWORD = "-";

    private static final ReentrantLock LOCK = new ReentrantLock();

    private static @Nullable ActiveContext active;

    /**
     * The resolved connection settings. {@link #toString()} masks the password.
     *
     * @param uri      the Bolt uri
     * @param username the username
     * @param password the password, or {@code null} for no authentication
     */
    private record ConnectionSettings(String uri, String username, @Nullable String password) {

        /** @return the uri, the username and a SHA-256 digest of the password, or {@code -} without a password */
        String key() {
            String secret = this.password;
            if (secret == null) {
                return this.uri + "\n" + this.username + "\n" + NO_PASSWORD;
            }
            try {
                byte[] passwordDigest = MessageDigest.getInstance("SHA-256").digest(secret.getBytes(StandardCharsets.UTF_8));
                return this.uri + "\n" + this.username + "\n" + HexFormat.of().formatHex(passwordDigest);
            } catch (NoSuchAlgorithmException e) {
                throw new IllegalStateException("SHA-256 is not available", e);
            }
        }

        /** @return the uri with the username, or with "without authentication" when no password is set; never the password */
        String location() {
            return this.password == null ? this.uri + " without authentication" : this.uri + " as " + this.username;
        }

        @Override
        public String toString() {
            return "ConnectionSettings[uri=" + this.uri + ", username=" + this.username + ", password=" + (this.password == null ? "none" : "***") + "]";
        }
    }

    /**
     * The running Spring context together with the connection settings it was started for. {@link #toString()} does not show the password, because
     * {@link ConnectionSettings#toString()} masks it.
     *
     * @param context  the running context
     * @param settings the connection settings of the context
     */
    private record ActiveContext(ConfigurableApplicationContext context, ConnectionSettings settings) {
    }

    static {
        Runtime.getRuntime().addShutdownHook(new Thread(Neo4jPersistenceHandlerProvider::closeContext, "neo4j-persistence-context-shutdown"));
    }

    @Override
    public Connection connection(ImmutableSortedMap<String, String> configuration) {
        ConnectionSettings settings = resolve(configuration);
        return new Connection(settings.key(), settings.location());
    }

    @Override
    public PersistenceHandler createHandler(ImmutableSortedMap<String, String> configuration) {
        ConnectionSettings settings = resolve(configuration);
        LOCK.lock();
        try {
            ConfigurableApplicationContext ctx = getOrStartContext(settings);
            verifyConnectivity(ctx);
            return ctx.getBean(Neo4jPersistenceHandler.class);
        } catch (RuntimeException ex) {
            throw new IllegalStateException("could not connect to Neo4j at " + settings.location() + ": " + ex.getMessage(), ex);
        } finally {
            LOCK.unlock();
        }
    }

    private static ConnectionSettings resolve(ImmutableSortedMap<String, String> configuration) {
        String uri = resolveSetting(configuration, KEY_URI, ENV_URI);
        String username = resolveSetting(configuration, KEY_USERNAME, ENV_USERNAME);
        String password = resolveSetting(configuration, KEY_PASSWORD, ENV_PASSWORD);
        return new ConnectionSettings(uri != null ? uri : DEFAULT_URI, username != null ? username : DEFAULT_USERNAME, password);
    }

    /**
     * Resolves a setting: the configuration map, then the environment variable (also read from a {@code .env} file). A blank value counts as not
     * set.
     *
     * @return the value, or {@code null} if neither the configuration map nor the environment sets a non-blank one
     */
    private static @Nullable String resolveSetting(ImmutableSortedMap<String, String> configuration, String key, String envVariable) {
        String configured = configuration.get(key);
        if (configured != null && !configured.isBlank()) {
            return configured;
        }
        String fromEnvironment = Environment.getEnv(envVariable);
        return fromEnvironment == null || fromEnvironment.isBlank() ? null : fromEnvironment;
    }

    private static ConfigurableApplicationContext getOrStartContext(ConnectionSettings settings) {
        ActiveContext current = active;
        if (current != null && current.context().isActive() && settings.equals(current.settings())) {
            return current.context();
        }
        closeContext();

        if (LOGGER.isDebugEnabled()) {
            LOGGER.debug("Starting the Neo4j persistence context ({})", settings.location());
        }

        // SpringApplicationBuilder.properties(...) only sets "default properties" (Spring Boot's lowest-precedence
        // source), which this module's own classpath application.properties would silently win over (it defines the
        // same keys with its own, fixed defaults). An initializer that adds a property source with addFirst() runs
        // before bean creation and outranks every other source, so these properties reliably reach the Neo4j driver
        // regardless of what application.properties says.
        String password = settings.password();
        Map<String, Object> connectionProperties = new LinkedHashMap<>();
        connectionProperties.put("spring.neo4j.uri", settings.uri());
        connectionProperties.put("spring.neo4j.authentication.username", settings.username());
        connectionProperties.put("spring.neo4j.authentication.password", password == null ? "" : password);
        connectionProperties.put("ardoco.persistence.neo4j.enabled", "true");
        connectionProperties.put("ardoco.persistence.neo4j.register-bridge", "false");
        connectionProperties.put("spring.neo4j.pool.metrics-enabled", "false");

        ConfigurableApplicationContext started = new SpringApplicationBuilder(Neo4jPersistenceContext.class).web(WebApplicationType.NONE)
                .bannerMode(Banner.Mode.OFF)
                .initializers(applicationContext -> applicationContext.getEnvironment()
                        .getPropertySources()
                        .addFirst(new MapPropertySource("persistenceBridgeConnectionProperties", connectionProperties)))
                .run();
        active = new ActiveContext(started, settings);
        return started;
    }

    /**
     * Verification attempts before giving up; see the retry note below. 5 attempts, 1200 ms apart (~4.8 s of
     * retrying) comfortably clears Neo4j's default {@code dbms.security.auth_lock_time} (5 s) if the very first
     * attempt tripped it.
     */
    private static final int VERIFY_CONNECTIVITY_ATTEMPTS = 5;
    private static final long VERIFY_CONNECTIVITY_RETRY_DELAY_MILLIS = 1200;

    private void verifyConnectivity(ConfigurableApplicationContext ctx) {
        Neo4jClient client = ctx.getBean(Neo4jClient.class);
        for (int attempt = 1; attempt < VERIFY_CONNECTIVITY_ATTEMPTS; attempt++) {
            try {
                client.query("RETURN 1").run();
                return;
            } catch (RuntimeException ex) {
                // A freshly started database (e.g. a Testcontainers instance right after its wait strategy passes)
                // can briefly reject the very first connection while its auth subsystem finishes initializing. A
                // couple of short retries absorb that without weakening fail-fast: a truly dead database still
                // aborts within about a second.
                sleepBriefly();
            }
        }
        try {
            client.query("RETURN 1").run();
        } catch (RuntimeException lastFailure) {
            // Neo4jInitializer swallows its own index-creation failures; without this explicit check, a dead database
            // would otherwise look like a successfully bootstrapped handler.
            closeContext();
            throw lastFailure;
        }
    }

    private static void sleepBriefly() {
        try {
            Thread.sleep(VERIFY_CONNECTIVITY_RETRY_DELAY_MILLIS);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }

    private static void closeContext() {
        LOCK.lock();
        try {
            ActiveContext current = active;
            if (current != null) {
                try {
                    current.context().close();
                } catch (RuntimeException ex) {
                    LOGGER.warn("Failed to close the previous Neo4j persistence context cleanly: {}", ex.toString());
                }
                active = null;
            }
        } finally {
            LOCK.unlock();
        }
    }

    /**
     * Test-only: force-closes a context started by this provider and forgets the active settings, so a test does
     * not leak a Spring context (or its beans' registration with {@code PersistenceBridge}) into the next one.
     */
    public static void resetForTesting() {
        closeContext();
    }
}
