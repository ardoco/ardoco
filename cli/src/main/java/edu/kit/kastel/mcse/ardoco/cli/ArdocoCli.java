/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.cli;

import java.io.IOException;
import java.io.InputStream;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.Properties;
import java.util.concurrent.Callable;
import java.util.function.Supplier;

import org.eclipse.collections.api.map.sorted.ImmutableSortedMap;

import edu.kit.kastel.mcse.ardoco.core.execution.ConfigurationHelper;
import picocli.CommandLine;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Model.OptionSpec;
import picocli.CommandLine.ParameterException;
import picocli.CommandLine.ParseResult;
import picocli.CommandLine.UnmatchedArgumentException;

/**
 * The command-line interface of ARDoCo.
 * <p>
 * Exit codes: {@value #EXIT_SUCCESS} on success, help, or version; {@value #EXIT_FAILURE} if the execution fails; {@value #EXIT_USAGE} on usage or input
 * errors.
 * <p>
 * This class must not hold a static logger: {@link #main(String[])} configures the logging before the first logger is created.
 */
public final class ArdocoCli {
    /** The name of the top-level command. */
    public static final String NAME = "ardoco";
    /** The name of the built-in command that shows the configuration; approaches must not use it as name. */
    static final String CONFIG_COMMAND = "config";
    /** Exit code on success, help, or version. */
    public static final int EXIT_SUCCESS = CommandLine.ExitCode.OK;
    /** Exit code if the execution fails. */
    public static final int EXIT_FAILURE = CommandLine.ExitCode.SOFTWARE;
    /** Exit code on usage or input errors. */
    public static final int EXIT_USAGE = CommandLine.ExitCode.USAGE;

    /** The system property of slf4j-simple for the log level; must be set before the first logger is created. */
    static final String LOG_LEVEL_PROPERTY = "org.slf4j.simpleLogger.defaultLogLevel";

    private static final String VERSION_RESOURCE = "version.properties";
    private static final String UNKNOWN_VERSION = "unknown";

    private final PrintWriter out;
    private final PrintWriter err;
    private final Supplier<ImmutableSortedMap<String, String>> defaultConfiguration;

    /**
     * Creates a command-line interface that writes to {@link System#out} and {@link System#err}.
     */
    @SuppressWarnings("java:S106") // The CLI writes its actual output to the standard streams
    public ArdocoCli() {
        this(new PrintWriter(System.out, true, StandardCharsets.UTF_8), new PrintWriter(System.err, true, StandardCharsets.UTF_8),
                ConfigurationHelper::getDefaultConfigurationOptions);
    }

    ArdocoCli(PrintWriter out, PrintWriter err, Supplier<ImmutableSortedMap<String, String>> defaultConfiguration) {
        this.out = out;
        this.err = err;
        this.defaultConfiguration = defaultConfiguration;
    }

    /**
     * Runs the command-line interface and exits the JVM with its exit code.
     *
     * @param args the command-line arguments
     */
    public static void main(String[] args) {
        configureLogging(args);
        System.exit(new ArdocoCli().run(args));
    }

    /**
     * Sets the log level to debug if the arguments contain {@value CommonOptions#VERBOSE_OPTION} (before {@code --}). Has to be called before the first
     * logger is created, as slf4j-simple reads the level only then.
     *
     * @param args the command-line arguments
     */
    static void configureLogging(String[] args) {
        if (isVerbose(args)) {
            System.setProperty(LOG_LEVEL_PROPERTY, "debug");
        }
    }

    /**
     * Returns whether the arguments contain {@value CommonOptions#VERBOSE_OPTION} (before {@code --}).
     *
     * @param args the command-line arguments
     * @return true if debug output is requested
     */
    private static boolean isVerbose(String[] args) {
        for (String arg : args) {
            if ("--".equals(arg)) {
                return false;
            }
            if (CommonOptions.VERBOSE_OPTION.equals(arg)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Runs the command-line interface with the given arguments.
     *
     * @param args the command-line arguments
     * @return the exit code
     */
    public int run(String... args) {
        try {
            return this.createCommandLine().execute(args);
        } finally {
            this.out.flush();
            this.err.flush();
        }
    }

    private CommandLine createCommandLine() {
        CommandSpec spec = CommandSpec.create().name(NAME).mixinStandardHelpOptions(true).versionProvider(() -> new String[] { "ARDoCo CLI " + version() });
        spec.usageMessage()
                .description("Runs ARDoCo approaches on your documentation, architecture models, and code.")
                .synopsisSubcommandLabel("COMMAND")
                .commandListHeading("%nCommands:%n");

        CommandSpec config = CommandSpec.create().name(CONFIG_COMMAND);
        addHelpOption(config);
        config.usageMessage().description("Shows the configuration of ARDoCo").synopsisSubcommandLabel("COMMAND").commandListHeading("%nCommands:%n");
        config.addSubcommand(ConfigDefaultsCommand.NAME, new ConfigDefaultsCommand(this.out, this.defaultConfiguration).spec());
        spec.addSubcommand(CONFIG_COMMAND, config);

        CommandLine commandLine = new CommandLine(spec);
        // Set after adding all subcommands: the settings apply only to the subcommands registered at this point
        commandLine.setOut(this.out);
        commandLine.setErr(this.err);
        commandLine.setExecutionStrategy(this::execute);
        commandLine.setParameterExceptionHandler(this::handleParameterException);
        commandLine.setExecutionExceptionHandler(this::handleExecutionException);
        return commandLine;
    }

    /**
     * Adds the option {@code -h, --help} to a subcommand. Subcommands do not get {@code --version}.
     *
     * @param spec the subcommand
     */
    static void addHelpOption(CommandSpec spec) {
        spec.addOption(OptionSpec.builder("-h", "--help").usageHelp(true).description("Show this help message and exit.").build());
    }

    private int execute(ParseResult parseResult) {
        Integer helpExitCode = CommandLine.executeHelpRequest(parseResult);
        if (helpExitCode != null) {
            return helpExitCode;
        }
        CommandLine command = parseResult.asCommandLineList().getLast();
        Object userObject = command.getCommandSpec().userObject();
        if (!(userObject instanceof Callable<?>) && !(userObject instanceof Runnable)) {
            throw new ParameterException(command, "Missing required command");
        }
        return new CommandLine.RunLast().execute(parseResult);
    }

    private int handleParameterException(ParameterException exception, String[] args) {
        CommandLine command = exception.getCommandLine();
        PrintWriter writer = command.getErr();
        writer.println(command.getColorScheme().errorText(exception.getMessage()));
        if (!UnmatchedArgumentException.printSuggestions(exception, writer)) {
            writer.println("Try '" + command.getCommandSpec().qualifiedName() + " --help' for more information.");
        }
        return command.getCommandSpec().exitCodeOnInvalidInput();
    }

    private int handleExecutionException(Exception exception, CommandLine command, ParseResult parseResult) {
        if (exception instanceof InvalidInputException) {
            return this.handleParameterException(new ParameterException(command, exception.getMessage(), exception), parseResult.originalArgs()
                    .toArray(String[]::new));
        }
        PrintWriter writer = command.getErr();
        writer.println(command.getColorScheme().errorText("Error: " + exception));
        exception.printStackTrace(writer);
        return command.getCommandSpec().exitCodeOnExecutionException();
    }

    private static String version() {
        try (InputStream stream = ArdocoCli.class.getResourceAsStream(VERSION_RESOURCE)) {
            if (stream == null) {
                return UNKNOWN_VERSION;
            }
            Properties properties = new Properties();
            properties.load(stream);
            return properties.getProperty("version", UNKNOWN_VERSION);
        } catch (IOException e) {
            return UNKNOWN_VERSION;
        }
    }
}
