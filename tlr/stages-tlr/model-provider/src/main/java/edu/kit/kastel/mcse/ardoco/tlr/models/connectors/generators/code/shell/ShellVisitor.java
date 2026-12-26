/* Licensed under MIT 2023-2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.code.shell;

import java.io.IOException;
import java.net.URI;
import java.nio.file.FileVisitResult;
import java.nio.file.FileVisitor;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;
import java.util.SortedSet;
import java.util.TreeSet;

import org.apache.commons.io.FilenameUtils;

import edu.kit.kastel.mcse.ardoco.core.api.models.CodeModel;
import edu.kit.kastel.mcse.ardoco.core.api.models.CodeModelWithCompilationUnits;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeCompilationUnit;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeItem;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeItemRepository;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.ProgrammingLanguage;
import edu.kit.kastel.mcse.ardoco.magika.FileTypePredictor;

public class ShellVisitor implements FileVisitor<Path> {
    private final Path startingDir;
    private final SortedSet<CodeItem> codeEndpoints;
    private final CodeItemRepository codeItemRepository;
    private final FileTypePredictor fileTypePredictor;

    public ShellVisitor(FileTypePredictor fileTypePredictor, CodeItemRepository codeItemRepository, Path startingDir) {
        this.fileTypePredictor = fileTypePredictor;
        this.codeItemRepository = codeItemRepository;
        this.startingDir = startingDir;
        codeEndpoints = new TreeSet<>();
    }

    public CodeModel getCodeModel() {
        return new CodeModelWithCompilationUnits(codeItemRepository, codeEndpoints);
    }

    @Override
    public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
        return FileVisitResult.CONTINUE;
    }

    @Override
    public FileVisitResult postVisitDirectory(Path dir, IOException exc) {
        return FileVisitResult.CONTINUE;
    }

    @Override
    public FileVisitResult visitFileFailed(Path file, IOException exc) {
        return FileVisitResult.CONTINUE;
    }

    @Override
    public FileVisitResult visitFile(Path path, BasicFileAttributes attrs) {
        if (!attrs.isRegularFile()) {
            return FileVisitResult.CONTINUE;
        }
        if (!fileTypePredictor.predictFileType(path).label().equals("shell")) {
            return FileVisitResult.CONTINUE;
        }

        String fileName = path.getFileName().toString();
        String extension = FilenameUtils.getExtension(fileName);
        String fileNameWithoutExtension = FilenameUtils.removeExtension(fileName);
        CodeCompilationUnit sourceFile = extractShellFile(path, fileNameWithoutExtension, extension);
        codeEndpoints.add(sourceFile);
        return FileVisitResult.CONTINUE;
    }

    private CodeCompilationUnit extractShellFile(Path path, String fileNameWithoutExtension, String extension) {
        List<String> pathElements = new ArrayList<>();

        // relativize path
        URI sourceFileUri = path.toUri();
        String relativePathString = startingDir.toUri().relativize(sourceFileUri).toString();
        Path relativePath = Path.of(relativePathString);

        for (int i = 0; i < relativePath.getNameCount() - 1; i++) {
            pathElements.add(relativePath.getName(i).toString());
        }
        return new CodeCompilationUnit(codeItemRepository, fileNameWithoutExtension, new TreeSet<>(), pathElements, extension, ProgrammingLanguage.SHELL, List
                .of());
    }
}
