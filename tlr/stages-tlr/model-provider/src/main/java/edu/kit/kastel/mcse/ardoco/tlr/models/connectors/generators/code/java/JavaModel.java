/* Licensed under MIT 2023-2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.code.java;

import java.nio.file.Path;
import java.util.*;

import org.apache.commons.io.FilenameUtils;
import org.eclipse.jdt.core.dom.*;

import edu.kit.kastel.mcse.ardoco.core.api.models.CodeModel;
import edu.kit.kastel.mcse.ardoco.core.api.models.CodeModelWithCompilationUnits;
import edu.kit.kastel.mcse.ardoco.core.api.models.CodeModelWithCompilationUnitsAndPackages;
import edu.kit.kastel.mcse.ardoco.core.api.models.Metamodel;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.*;
import edu.kit.kastel.mcse.ardoco.core.architecture.Deterministic;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.code.java.finder.EnumDeclarationFinder;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.code.java.finder.MethodDeclarationFinder;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.code.java.finder.TypeDeclarationFinder;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.code.java.finder.TypeFinder;

@Deterministic
public final class JavaModel {

    private final CodeItemRepository codeItemRepository;
    private final SortedSet<CodeItem> content;
    private final Set<JavaType> javaTypes;
    private final Set<JavaClassifier> javaClassifiers;
    private final Set<JavaInterface> javaInterfaces;
    private CodeModelWithCompilationUnits codeModel;

    public JavaModel(CodeItemRepository codeItemRepository, SortedMap<String, CompilationUnit> compUnitMap) {
        this.codeItemRepository = codeItemRepository;
        this.content = new TreeSet<>();
        javaTypes = new LinkedHashSet<>();
        javaClassifiers = new LinkedHashSet<>();
        javaInterfaces = new LinkedHashSet<>();
        initModel(compUnitMap);
    }

    public CodeModel getCodeModel(Metamodel representation) {
        return switch (representation) {
            case CODE_WITH_COMPILATION_UNITS_AND_PACKAGES -> new CodeModelWithCompilationUnitsAndPackages(codeItemRepository, content);
            case CODE_WITH_COMPILATION_UNITS -> codeModel;
            default -> throw new IllegalArgumentException("Unsupported metamodel: " + representation);
        };

    }

    private void addType(Datatype codeType, AbstractTypeDeclaration abstractTypeDeclaration) {
        ITypeBinding binding = abstractTypeDeclaration.resolveBinding();
        if (null == binding) {
            return;
        }
        javaTypes.add(new JavaType(codeType, binding, getReferencedBindings(abstractTypeDeclaration)));
    }

    private void addClassifier(ClassUnit codeClassifier, AbstractTypeDeclaration abstractTypeDeclaration) {
        ITypeBinding binding = abstractTypeDeclaration.resolveBinding();
        if (null == binding) {
            return;
        }
        javaClassifiers.add(new JavaClassifier(codeClassifier, binding));
        addType(codeClassifier, abstractTypeDeclaration);
    }

    private void addInterface(InterfaceUnit codeInterface, TypeDeclaration typeDeclaration) {
        ITypeBinding binding = typeDeclaration.resolveBinding();
        if (null == binding) {
            return;
        }
        javaInterfaces.add(new JavaInterface(codeInterface, binding));
        addType(codeInterface, typeDeclaration);
    }

    private record JavaType(Datatype codeType, ITypeBinding binding, List<ITypeBinding> referencedBindings) {
    }

    private record JavaClassifier(ClassUnit codeClassifier, ITypeBinding binding) {
    }

    private record JavaInterface(InterfaceUnit codeInterface, ITypeBinding binding) {
    }

    //

    private void initImplementedInterfaces() {
        for (JavaClassifier javaClassifier : javaClassifiers) {
            ITypeBinding binding = javaClassifier.binding();
            ITypeBinding[] implInterfacesBindings = binding.getInterfaces();
            List<JavaInterface> javaImplInterfaces = Arrays.stream(implInterfacesBindings)
                    .flatMap(implInterfaceBinding -> javaInterfaces.stream()
                            .filter(javaInterface -> javaInterface.binding().getErasure().isEqualTo(implInterfaceBinding.getErasure()))
                            .findFirst()
                            .stream())
                    .toList();
            SortedSet<Datatype> codeImplInterfaces = new TreeSet<>();
            for (JavaInterface javaImplInterface : javaImplInterfaces) {
                codeImplInterfaces.add(javaImplInterface.codeInterface());
            }
            javaClassifier.codeClassifier().setImplementedTypes(codeImplInterfaces);
        }
    }

    private void initExtendedInterfaces() {
        for (JavaInterface javaInterface : javaInterfaces) {
            ITypeBinding binding = javaInterface.binding();
            ITypeBinding[] extendedInterfacesBindings = binding.getInterfaces();
            List<JavaInterface> javaExtendedInterfaces = Arrays.stream(extendedInterfacesBindings)
                    .flatMap(extendedInterfaceBinding -> javaInterfaces.stream()
                            .filter(otherJavaInterface -> otherJavaInterface.binding().getErasure().isEqualTo(extendedInterfaceBinding.getErasure()))
                            .findFirst()
                            .stream())
                    .toList();
            SortedSet<Datatype> codeExtendedInterfaces = new TreeSet<>();
            for (JavaInterface javaExtendedInterface : javaExtendedInterfaces) {
                codeExtendedInterfaces.add(javaExtendedInterface.codeInterface());
            }
            javaInterface.codeInterface().setExtendedTypes(codeExtendedInterfaces);
        }
    }

    private void initSuperclasses() {
        for (JavaClassifier javaClassifier : javaClassifiers) {
            ITypeBinding binding = javaClassifier.binding();
            ITypeBinding superclassBinding = binding.getSuperclass();
            if (null == superclassBinding) {
                continue;
            }
            Optional<JavaClassifier> javaSuperclass = javaClassifiers.stream()
                    .filter(otherJavaClass -> otherJavaClass.binding().getErasure().isEqualTo(superclassBinding.getErasure()))
                    .findFirst();
            if (javaSuperclass.isEmpty()) {
                continue;
            }
            SortedSet<Datatype> superclasses = new TreeSet<>();
            superclasses.add(javaSuperclass.get().codeClassifier());
            javaClassifier.codeClassifier().setExtendedTypes(superclasses);
        }
    }

    private void initDependencies() {
        for (JavaType javaType : javaTypes) {
            List<ITypeBinding> referencedBindings = javaType.referencedBindings();
            SortedSet<Datatype> dependencies = new TreeSet<>();
            for (ITypeBinding referencedBinding : referencedBindings) {
                javaTypes.stream()
                        .filter(otherJavaType -> otherJavaType.binding().getErasure().isEqualTo(referencedBinding.getErasure()))
                        .findFirst()
                        .ifPresent(referencedJavaType -> dependencies.add(referencedJavaType.codeType()));
            }
            javaType.codeType().setDatatypeReference(dependencies);
        }
    }

    /**
     * Returns the fully-qualified names of all imports declared in the given AST
     * compilation unit.
     */
    private static List<String> extractImportedModuleNames(CompilationUnit astUnit) {
        @SuppressWarnings("unchecked") List<ImportDeclaration> imports = astUnit.imports();
        List<String> importedNames = new ArrayList<>();
        for (ImportDeclaration importDeclaration : imports) {
            importedNames.add(importDeclaration.getName().getFullyQualifiedName());
        }
        return importedNames;
    }

    private static List<ITypeBinding> getReferencedBindings(AbstractTypeDeclaration abstractTypeDeclaration) {
        @SuppressWarnings("unchecked") List<BodyDeclaration> bodyDeclarations = abstractTypeDeclaration.bodyDeclarations();
        List<Type> referencedTypes = new ArrayList<>();
        for (BodyDeclaration bodyDeclaration : bodyDeclarations) {
            referencedTypes.addAll(TypeFinder.find(bodyDeclaration));
        }
        List<ITypeBinding> referencedBindings = new ArrayList<>();
        for (Type referencedType : referencedTypes) {
            ITypeBinding referencedBinding = referencedType.resolveBinding();
            if (null == referencedBinding) {
                continue;
            }
            referencedBindings.add(referencedBinding);
        }
        return referencedBindings;
    }

    //

    private void initModel(SortedMap<String, CompilationUnit> compUnitMap) {

        SortedSet<CodePackage> codePackages = new TreeSet<>();
        SortedSet<CodeCompilationUnit> codeCompilationUnits = new TreeSet<>();

        for (var entry : compUnitMap.entrySet()) {
            CompilationUnit compilationUnit = entry.getValue();
            PackageDeclaration packageDeclaration = compilationUnit.getPackage();
            Path path = Path.of(entry.getKey());
            String fileName = path.getFileName().toString();
            String fileNameWithoutExtension = FilenameUtils.removeExtension(fileName);
            String extension = FilenameUtils.getExtension(fileName);
            List<String> pathElements = new ArrayList<>();
            for (int i = 0; i < path.getNameCount() - 1; i++) {
                pathElements.add(path.getName(i).toString());
            }
            List<String> packageNames = new ArrayList<>();
            if (null != packageDeclaration) {
                Name fullName = packageDeclaration.getName();
                packageNames = getPackageNames(fullName);
            }
            List<String> importedModuleNames = extractImportedModuleNames(compilationUnit);
            CodeCompilationUnit codeCompilationUnit = new CodeCompilationUnit(codeItemRepository, fileNameWithoutExtension, new TreeSet<>(), pathElements,
                    extension, ProgrammingLanguage.JAVA, importedModuleNames);
            codeCompilationUnits.add(codeCompilationUnit);
            if (null != packageDeclaration) {
                CodePackage codePackage = getPackage(packageNames, codeCompilationUnit);
                codePackages.add(codePackage);
            } else {
                content.add(codeCompilationUnit);
            }
            List<Datatype> types = extractTypes(compilationUnit);
            for (Datatype type : types) {
                type.setCompilationUnit(codeCompilationUnit);
            }
            codeCompilationUnit.setContent(types);
        }

        Set<CodePackage> mergedCodePackages = mergePackages(codePackages);
        initImplementedInterfaces();
        initExtendedInterfaces();
        initSuperclasses();
        initDependencies();

        content.addAll(mergedCodePackages);

        codeModel = new CodeModelWithCompilationUnits(codeItemRepository, content);
    }

    private List<Datatype> extractTypes(CompilationUnit compilationUnit) {
        Map<ASTNode, Datatype> codeTypes = new LinkedHashMap<>();
        Set<TypeDeclaration> typeDeclarations = TypeDeclarationFinder.find(compilationUnit);
        for (TypeDeclaration typeDeclaration : typeDeclarations) {
            codeTypes.put(typeDeclaration, processTypeDeclaration(typeDeclaration, compilationUnit));
        }
        Set<EnumDeclaration> enumDeclarations = EnumDeclarationFinder.find(compilationUnit);
        for (EnumDeclaration enumDeclaration : enumDeclarations) {
            codeTypes.put(enumDeclaration, processEnumDeclaration(enumDeclaration, compilationUnit));
        }
        for (var entry : codeTypes.entrySet()) {
            ASTNode node = entry.getKey();
            Datatype codeType = entry.getValue();
            if (codeTypes.containsKey(node.getParent())) {
                codeType.setParentDatatype(codeTypes.get(node.getParent()));
            }
        }
        return codeTypes.values().stream().toList();
    }

    private ClassUnit processEnumDeclaration(EnumDeclaration enumDeclaration, CompilationUnit compilationUnit) {
        String name = enumDeclaration.getName().getIdentifier();
        SortedSet<ControlElement> declaredMethods = extractMethods(enumDeclaration, compilationUnit);
        int startLine = compilationUnit.getLineNumber(enumDeclaration.getStartPosition());
        int endLine = compilationUnit.getLineNumber(enumDeclaration.getStartPosition() + enumDeclaration.getLength());
        ClassUnit codeClassifier = new ClassUnit(codeItemRepository, name, declaredMethods, startLine, endLine);
        addClassifier(codeClassifier, enumDeclaration);
        return codeClassifier;
    }

    private Datatype processTypeDeclaration(TypeDeclaration typeDeclaration, CompilationUnit compilationUnit) {
        String name = typeDeclaration.getName().getIdentifier();
        SortedSet<ControlElement> declaredMethods = extractMethods(typeDeclaration, compilationUnit);
        int startLine = compilationUnit.getLineNumber(typeDeclaration.getStartPosition());
        int endLine = compilationUnit.getLineNumber(typeDeclaration.getStartPosition() + typeDeclaration.getLength());
        Datatype codeType;
        if (typeDeclaration.isInterface()) {
            InterfaceUnit codeInterface = new InterfaceUnit(codeItemRepository, name, declaredMethods, startLine, endLine);
            addInterface(codeInterface, typeDeclaration);
            codeType = codeInterface;
        } else {
            ClassUnit classifier = new ClassUnit(codeItemRepository, name, declaredMethods, startLine, endLine);
            addClassifier(classifier, typeDeclaration);
            codeType = classifier;
        }
        return codeType;
    }

    private SortedSet<ControlElement> extractMethods(ASTNode node, CompilationUnit compilationUnit) {
        SortedSet<ControlElement> declaredMethods = new TreeSet<>();
        Set<MethodDeclaration> methodDeclarations = MethodDeclarationFinder.find(node);
        for (MethodDeclaration methodDeclaration : methodDeclarations) {
            declaredMethods.add(extractMethod(methodDeclaration, compilationUnit));
        }
        return declaredMethods;
    }

    private ControlElement extractMethod(MethodDeclaration methodDeclaration, CompilationUnit compilationUnit) {
        int startLine = compilationUnit.getLineNumber(methodDeclaration.getStartPosition());
        int endLine = compilationUnit.getLineNumber(methodDeclaration.getStartPosition() + methodDeclaration.getLength());
        List<String> calleeNames = new ArrayList<>();
        methodDeclaration.accept(new ASTVisitor() {
            @Override
            public boolean visit(MethodInvocation node) {
                calleeNames.add(node.getName().getIdentifier());
                return true;
            }

            @Override
            public boolean visit(ClassInstanceCreation node) {
                ITypeBinding typeBinding = node.getType().resolveBinding();
                String typeName = (null != typeBinding) ? typeBinding.getErasure().getName() : node.getType().toString();
                calleeNames.add(typeName);
                return true;
            }
        });
        return new ControlElement(codeItemRepository, methodDeclaration.getName().getIdentifier(), startLine, endLine, calleeNames);
    }

    private static List<String> getPackageNames(Name name) {
        List<String> packageNames = new ArrayList<>();
        if (name.isQualifiedName()) {
            QualifiedName qualifiedName = (QualifiedName) name;
            packageNames.addAll(getPackageNames(qualifiedName.getQualifier()));
            packageNames.addAll(getPackageNames(qualifiedName.getName()));
        } else if (name.isSimpleName()) {
            SimpleName simpleName = (SimpleName) name;
            packageNames.add(simpleName.getIdentifier());
        } else {
            throw new IllegalStateException("The name must be a qualified or a simple name");
        }
        return packageNames;
    }

    private CodePackage getPackage(List<String> packageNames, CodeCompilationUnit codeCompilationUnit) {
        if (packageNames.isEmpty()) {
            return null;
        }
        List<String> packageNamesCopy = new ArrayList<>(packageNames);
        String name = packageNamesCopy.removeFirst();
        CodePackage codePackage = new CodePackage(codeItemRepository, name);
        CodePackage childCodePackage = getPackage(packageNamesCopy, codeCompilationUnit);
        if (null == childCodePackage) {
            codePackage.addContent(codeCompilationUnit);
        } else {
            codePackage.addContent(childCodePackage);
        }
        return codePackage;
    }

    private Set<CodePackage> mergePackages(Set<CodePackage> packages) {
        Map<String, CodePackage> packageMap = new LinkedHashMap<>();
        List<CodePackage> packageList = new ArrayList<>(packages);
        for (CodePackage codePackage : packageList) {
            if (packageMap.containsKey(codePackage.getName())) {
                CodePackage existingCodePackage = packageMap.get(codePackage.getName());
                existingCodePackage.addContent(codePackage.getContent());
                codeItemRepository.removeCodeItem(codePackage);
            } else {
                packageMap.put(codePackage.getName(), codePackage);
            }
        }
        for (CodePackage codePackage : packageMap.values()) {
            List<CodeModule> mergedPackageElements = new ArrayList<>();
            mergedPackageElements.addAll(codePackage.getCompilationUnits());
            mergedPackageElements.addAll(mergePackages(codePackage.getSubpackages()));
            for (CodeModule packageElement : mergedPackageElements) {
                packageElement.setParent(codePackage);
            }
            codePackage.setContent(mergedPackageElements);
        }
        return new LinkedHashSet<>(packageMap.values());
    }
}
