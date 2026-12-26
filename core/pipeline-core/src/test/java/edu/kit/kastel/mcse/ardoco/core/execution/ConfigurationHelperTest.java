/* Licensed under MIT 2022-2026. */
package edu.kit.kastel.mcse.ardoco.core.execution;

import java.util.List;
import java.util.Map;

import org.eclipse.collections.api.factory.SortedMaps;
import org.eclipse.collections.api.map.sorted.ImmutableSortedMap;
import org.eclipse.collections.api.map.sorted.MutableSortedMap;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import edu.kit.kastel.mcse.ardoco.core.architecture.Deterministic;
import edu.kit.kastel.mcse.ardoco.core.configuration.AbstractConfigurable;
import edu.kit.kastel.mcse.ardoco.core.configuration.ChildClassConfigurable;
import edu.kit.kastel.mcse.ardoco.core.configuration.Configurable;

@Deterministic
class ConfigurationHelperTest {

    @Test
    void getDefaultConfigurationOptionsTest() {
        var configs = ConfigurationHelper.getDefaultConfigurationOptions();
        Assertions.assertNotNull(configs);

        for (var entry : configs.castToSortedMap().entrySet()) {
            Assertions.assertAll(//
                    () -> Assertions.assertNotNull(entry.getKey()), //
                    () -> Assertions.assertNotNull(entry.getValue()));
        }
    }

    @Test
    void testBasicConfigurable() throws Exception {
        MutableSortedMap<String, String> configs = SortedMaps.mutable.empty();
        ConfigurationHelper.processConfigurationOfClass(configs, TestConfigurable.class);
        Assertions.assertEquals(5, configs.size());

        var t = new TestConfigurable();

        Assertions.assertEquals(24, t.testInt);
        Assertions.assertEquals(24, t.testIntNo);
        Assertions.assertEquals(2.0, t.testDouble);
        Assertions.assertEquals(2.0, t.testDoubleNo);
        Assertions.assertTrue(t.testBool);
        Assertions.assertTrue(t.testBoolNo);
        Assertions.assertEquals(List.of("A", "B", "C"), t.testList);
        Assertions.assertEquals(List.of("A", "B", "C"), t.testListNo);
        Assertions.assertEquals(TestConfigurable.MyEnum.A, t.testEnum);
        Assertions.assertEquals(TestConfigurable.MyEnum.B, t.testEnumNo);

        //@formatter:off
        configs = SortedMaps.mutable.ofSortedMap(Map.of(//
                TestConfigurable.class.getSimpleName() + AbstractConfigurable.CLASS_ATTRIBUTE_CONNECTOR + "testInt", "42", //
                TestConfigurable.class.getSimpleName() + AbstractConfigurable.CLASS_ATTRIBUTE_CONNECTOR + "testIntNo", "42", //
                TestConfigurable.class.getSimpleName() + AbstractConfigurable.CLASS_ATTRIBUTE_CONNECTOR + "testDouble", "48", //
                TestConfigurable.class.getSimpleName() + AbstractConfigurable.CLASS_ATTRIBUTE_CONNECTOR + "testDoubleNo", "48", //
                TestConfigurable.class.getSimpleName() + AbstractConfigurable.CLASS_ATTRIBUTE_CONNECTOR + "testBool", "false", //
                TestConfigurable.class.getSimpleName() + AbstractConfigurable.CLASS_ATTRIBUTE_CONNECTOR + "testBoolNo", "false", //
                TestConfigurable.class.getSimpleName() + AbstractConfigurable.CLASS_ATTRIBUTE_CONNECTOR + "testList", String.join(AbstractConfigurable.LIST_SEPARATOR, "X", "Y", "Z"), //
                TestConfigurable.class.getSimpleName() + AbstractConfigurable.CLASS_ATTRIBUTE_CONNECTOR + "testListNo", String.join(AbstractConfigurable.LIST_SEPARATOR, "X", "Y", "Z"), //
                TestConfigurable.class.getSimpleName() + AbstractConfigurable.CLASS_ATTRIBUTE_CONNECTOR + "testEnum", TestConfigurable.MyEnum.C.name(), //
                TestConfigurable.class.getSimpleName() + AbstractConfigurable.CLASS_ATTRIBUTE_CONNECTOR + "testEnumNo", TestConfigurable.MyEnum.C.name()

        ));
        //@formatter:on

        t.applyConfiguration(configs.toImmutable());
        Assertions.assertEquals(42, t.testInt);
        Assertions.assertEquals(24, t.testIntNo);
        Assertions.assertEquals(48, t.testDouble);
        Assertions.assertEquals(2.0, t.testDoubleNo);
        Assertions.assertFalse(t.testBool);
        Assertions.assertTrue(t.testBoolNo);
        Assertions.assertEquals(List.of("X", "Y", "Z"), t.testList);
        Assertions.assertEquals(List.of("A", "B", "C"), t.testListNo);
        Assertions.assertEquals(TestConfigurable.MyEnum.C, t.testEnum);
        Assertions.assertEquals(TestConfigurable.MyEnum.B, t.testEnumNo);

    }

    @Test
    void testBaseAndChildConfigurable() throws Exception {
        MutableSortedMap<String, String> configs = SortedMaps.mutable.empty();
        ConfigurationHelper.processConfigurationOfClass(configs, TestBaseConfigurable.class);
        Assertions.assertEquals(1, configs.size());
        Assertions.assertEquals("1", configs.get(TestBaseConfigurable.class.getSimpleName() + AbstractConfigurable.CLASS_ATTRIBUTE_CONNECTOR + "value"));

        configs = SortedMaps.mutable.empty();
        ConfigurationHelper.processConfigurationOfClass(configs, TestChildConfigurable.class);
        Assertions.assertEquals(1, configs.size());
        Assertions.assertEquals("2", configs.get(TestChildConfigurable.class.getSimpleName() + AbstractConfigurable.CLASS_ATTRIBUTE_CONNECTOR + "value"));

        configs = SortedMaps.mutable.ofSortedMap(Map.of(//
                TestBaseConfigurable.class.getSimpleName() + AbstractConfigurable.CLASS_ATTRIBUTE_CONNECTOR + "value", "42", //
                TestChildConfigurable.class.getSimpleName() + AbstractConfigurable.CLASS_ATTRIBUTE_CONNECTOR + "value", "43" //
        ));

        var t1 = new TestBaseConfigurable();
        t1.applyConfiguration(configs.toImmutable());
        Assertions.assertEquals(42, t1.value);

        var t2 = new TestChildConfigurable();
        t2.applyConfiguration(configs.toImmutable());
        Assertions.assertEquals(43, t2.value);
    }

    @Test
    void configurationKeysOfAbstractClasses() {
        var keys = ConfigurationHelper.getConfigurationKeys();
        String connector = AbstractConfigurable.CLASS_ATTRIBUTE_CONNECTOR;

        // plain fields of abstract classes are keyed by the declaring class
        Assertions.assertTrue(keys.contains(TestAbstractConfigurable.class.getSimpleName() + connector + "plain"));
        // child class fields are keyed by the concrete class only
        Assertions.assertTrue(keys.contains(TestConcreteConfigurable.class.getSimpleName() + connector + "perChild"));
        Assertions.assertFalse(keys.contains(TestAbstractConfigurable.class.getSimpleName() + connector + "perChild"));
        // the framework's abstract classes have no key for their child class fields
        Assertions.assertFalse(keys.contains("AbstractExecutionStage" + connector + "enabledAgents"));
        Assertions.assertFalse(keys.contains("PipelineAgent" + connector + "enabledInformants"));
    }

    private abstract static class TestAbstractConfigurable extends AbstractConfigurable {
        @Configurable
        private int plain = 1;
        @Configurable
        @ChildClassConfigurable
        private int perChild = 2;

        @Override
        protected void delegateApplyConfigurationToInternalObjects(ImmutableSortedMap<String, String> additionalConfiguration) {
            // NOP
        }
    }

    private static final class TestConcreteConfigurable extends TestAbstractConfigurable {
    }

    private static class TestBaseConfigurable extends AbstractConfigurable {
        @Configurable
        @ChildClassConfigurable
        public int value;

        public TestBaseConfigurable() {
            value = 1;
        }

        @Override
        protected void delegateApplyConfigurationToInternalObjects(ImmutableSortedMap<String, String> additionalConfiguration) {
            // NOP
        }
    }

    private static final class TestChildConfigurable extends TestBaseConfigurable {
        public TestChildConfigurable() {
            super();
            value = 2;
        }
    }

    private static final class TestConfigurable extends AbstractConfigurable {

        @Configurable
        private int testInt = 24;
        @Configurable
        private double testDouble = 2.0;
        @Configurable
        private boolean testBool = true;
        @Configurable
        private List<String> testList = List.of("A", "B", "C");
        @Configurable
        private MyEnum testEnum = MyEnum.A;

        private int testIntNo = 24;
        private double testDoubleNo = 2.0;
        private boolean testBoolNo = true;
        private List<String> testListNo = List.of("A", "B", "C");
        private MyEnum testEnumNo = MyEnum.B;

        public TestConfigurable() {
            // NOP
        }

        @Override
        protected void delegateApplyConfigurationToInternalObjects(ImmutableSortedMap<String, String> additionalConfiguration) {
        }

        private enum MyEnum {
            A, B, C
        }
    }
}
