/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.common.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.eclipse.collections.api.factory.SortedMaps;
import org.junit.jupiter.api.Test;

class RunMetadataFilterTest {

    @Test
    void dropsSecretLikeKeys() {
        assertThat(RunMetadataFilter.isSecretLikeKey("Neo4jPersistenceHandlerProvider::password")).isTrue();
        assertThat(RunMetadataFilter.isSecretLikeKey("apiKey")).isTrue();
        assertThat(RunMetadataFilter.isSecretLikeKey("X-TOKEN")).isTrue();
    }

    @Test
    void keepsNonSecretKeys() {
        assertThat(RunMetadataFilter.isSecretLikeKey("PersistenceBridge::storage")).isFalse();
    }

    @Test
    void keyWordInClassNameIsKept() {
        assertThat(RunMetadataFilter.isSecretLikeKey("KeywordInformant::threshold")).isFalse();
    }

    @Test
    void keyWordInsideFieldNameIsKept() {
        assertThat(RunMetadataFilter.isSecretLikeKey("X::keywordList")).isFalse();
    }

    @Test
    void credentialFieldIsDropped() {
        assertThat(RunMetadataFilter.isSecretLikeKey("X::apiCredential")).isTrue();
    }

    @Test
    void masksUserInfoInBoltUri() {
        assertThat(RunMetadataFilter.maskUserInfo("bolt://user:pass@127.0.0.1:7687")).isEqualTo("bolt://***@127.0.0.1:7687");
    }

    @Test
    void masksUserInfoInNeo4jPlusSUri() {
        assertThat(RunMetadataFilter.maskUserInfo("neo4j+s://user:pass@host")).isEqualTo("neo4j+s://***@host");
    }

    @Test
    void masksWholeUserInfoWhenThePasswordContainsAnAtSign() {
        assertThat(RunMetadataFilter.maskUserInfo("bolt://neo4j:p@ss@host:7687")).isEqualTo("bolt://***@host:7687");
    }

    @Test
    void leavesAtSignInThePathUnchanged() {
        assertThat(RunMetadataFilter.maskUserInfo("bolt://host/db@x")).isEqualTo("bolt://host/db@x");
    }

    @Test
    void leavesUriWithoutUserInfoUnchanged() {
        assertThat(RunMetadataFilter.maskUserInfo("bolt://127.0.0.1:7687")).isEqualTo("bolt://127.0.0.1:7687");
    }

    @Test
    void leavesPlainStringWithAtSignUnchanged() {
        assertThat(RunMetadataFilter.maskUserInfo("foo@bar")).isEqualTo("foo@bar");
    }

    @Test
    void filterSecretsDropsAndMasksAndReportsDroppedKeys() {
        var configuration = SortedMaps.immutable.of("PersistenceBridge::storage", "knowledgegraph", "Neo4jPersistenceHandlerProvider::password",
                "s3cr3t-run-metadata-test", "Neo4jPersistenceHandlerProvider::uri", "bolt://user:s3cr3t-run-metadata-test@127.0.0.1:7687");

        List<String> droppedKeys = new ArrayList<>();
        var filtered = RunMetadataFilter.filterSecrets(configuration, droppedKeys);

        assertThat(filtered).containsEntry("PersistenceBridge::storage", "knowledgegraph")
                .containsEntry("Neo4jPersistenceHandlerProvider::uri", "bolt://***@127.0.0.1:7687");
        assertThat(filtered.containsKey("Neo4jPersistenceHandlerProvider::password")).isFalse();
        assertThat(filtered.toString()).doesNotContain("s3cr3t-run-metadata-test");
        assertThat(droppedKeys).containsExactly("Neo4jPersistenceHandlerProvider::password");
    }
}
