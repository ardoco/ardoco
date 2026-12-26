/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.execution.approach;

import java.nio.file.Path;

import org.eclipse.collections.api.factory.Lists;
import org.eclipse.collections.api.list.ImmutableList;

/**
 * The standard inputs of approaches. Each kind defines the type of the field that receives it, its option names, and a default description.
 */
public enum InputKind {
    /** The textual software architecture documentation. */
    TEXT(Path.class, "-d", "--documentation", "Software architecture documentation (text file)"),
    /** The software architecture model together with its format. */
    ARCHITECTURE_MODEL(ArchitectureInput.class, "-m", "--model", "Software architecture model file (format given by " + InputKind.MODEL_FORMAT_OPTION + ")"),
    /** The source code, either as directory or as code model file ({@code .acm}). */
    CODE(Path.class, "-c", "--code", "Source code directory or code model file (.acm)");

    /** The option name of the format of the architecture model, see {@link #ARCHITECTURE_MODEL}. */
    public static final String MODEL_FORMAT_OPTION = "--model-format";
    /** The description of the format option of the architecture model. */
    public static final String MODEL_FORMAT_DESCRIPTION = "Format of the software architecture model";

    private final Class<?> fieldType;
    private final String shortOption;
    private final String longOption;
    private final String defaultDescription;

    InputKind(Class<?> fieldType, String shortOption, String longOption, String defaultDescription) {
        this.fieldType = fieldType;
        this.shortOption = shortOption;
        this.longOption = longOption;
        this.defaultDescription = defaultDescription;
    }

    /**
     * Returns the type a field annotated with this input kind must have.
     *
     * @return the field type
     */
    public Class<?> fieldType() {
        return this.fieldType;
    }

    /**
     * Returns the short option name, e.g., {@code -d}.
     *
     * @return the short option name
     */
    public String shortOption() {
        return this.shortOption;
    }

    /**
     * Returns the long option name, e.g., {@code --documentation}.
     *
     * @return the long option name
     */
    public String longOption() {
        return this.longOption;
    }

    /**
     * Returns the option names of the input itself (short and long name).
     *
     * @return the option names of the input
     */
    public ImmutableList<String> optionNames() {
        return Lists.immutable.of(this.shortOption, this.longOption);
    }

    /**
     * Returns all option names this input kind occupies, i.e., its {@link #optionNames()} and, for {@link #ARCHITECTURE_MODEL}, the
     * {@link #MODEL_FORMAT_OPTION}.
     *
     * @return all option names of this input kind
     */
    public ImmutableList<String> allOptionNames() {
        if (this == ARCHITECTURE_MODEL) {
            return this.optionNames().newWith(MODEL_FORMAT_OPTION);
        }
        return this.optionNames();
    }

    /**
     * Returns the description used if the {@link Input} does not define one.
     *
     * @return the default description
     */
    public String defaultDescription() {
        return this.defaultDescription;
    }
}
