package com.revq.platform.service;

import com.github.javaparser.StaticJavaParser;
import com.github.javaparser.ParserConfiguration;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.*;
import com.github.javaparser.ast.expr.*;
import com.github.javaparser.ast.stmt.*;
import com.github.javaparser.ast.type.ClassOrInterfaceType;
import com.github.javaparser.ast.visitor.VoidVisitorAdapter;
import com.revq.platform.config.RevqProperties;
import com.revq.platform.dto.ArchitectureGraph;
import com.revq.platform.dto.ClassNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Statically "reverse engineers" a checked-out Java codebase: walks every
 * .java source file with JavaParser and rebuilds a structural model of the
 * system - types, their kind (class/interface/enum/record), inheritance,
 * field/method counts, an approximate cyclomatic complexity per type, and a
 * package-level dependency graph derived from type references.
 *
 * This mirrors what commercial reverse-engineering tools do at the "static
 * structure" layer, deliberately kept independent of a running JVM
 * (no classloading, no reflection) so it works against arbitrary third-party
 * codebases such as SonarQube's own multi-module source tree.
 */
@Service
public class ReverseEngineeringService {

    private static final Logger log = LoggerFactory.getLogger(ReverseEngineeringService.class);

    private final RevqProperties properties;

    public ReverseEngineeringService(RevqProperties properties) {
        this.properties = properties;
        StaticJavaParser.getConfiguration()
                .setLanguageLevel(ParserConfiguration.LanguageLevel.JAVA_17);
    }

    public ArchitectureGraph analyze(Path sourceRoot) {
        List<Path> javaFiles = collectJavaFiles(sourceRoot);
        log.info("Reverse engineering {} Java source files under {}", javaFiles.size(), sourceRoot);

        List<ClassNode> nodes = new ArrayList<>();

        for (Path file : javaFiles) {
            try {
                CompilationUnit cu = StaticJavaParser.parse(file);
                String pkg = cu.getPackageDeclaration()
                        .map(pd -> pd.getNameAsString())
                        .orElse("(default)");

                cu.findAll(TypeDeclaration.class).forEach(type -> {
                    if (type.isNestedType()) {
                        return; // keep the graph at top-level-type granularity to stay legible
                    }
                    nodes.add(buildClassNode(type, pkg));
                });

            } catch (Exception e) {
                // Parsing real-world, multi-module repos will always hit a handful of
                // files that need a full symbol-solver classpath; we skip and continue
                // rather than aborting the whole reverse-engineering pass.
                log.debug("Skipping unparsable file {}: {}", file, e.getMessage());
            }
        }

        return buildGraph(nodes);
    }

    // ---------------------------------------------------------------------

    private List<Path> collectJavaFiles(Path root) {
        try (Stream<Path> walk = Files.walk(root)) {
            return walk
                    .filter(Files::isRegularFile)
                    .filter(p -> p.toString().endsWith(".java"))
                    .filter(p -> !p.toString().contains(File_SEP + "test" + File_SEP))
                    .filter(p -> !p.toString().contains(File_SEP + "target" + File_SEP))
                    .filter(p -> !p.toString().contains(File_SEP + "build" + File_SEP))
                    .limit(properties.getMaxFilesToParse())
                    .collect(Collectors.toList());
        } catch (IOException e) {
            log.warn("Failed to walk source tree {}: {}", root, e.getMessage());
            return List.of();
        }
    }

    private static final String File_SEP = java.io.File.separator;

    @SuppressWarnings({"unchecked", "rawtypes"})
    private ClassNode buildClassNode(TypeDeclaration type, String pkg) {
        ClassNode node = new ClassNode();
        String simpleName = type.getNameAsString();
        node.setSimpleName(simpleName);
        node.setPackageName(pkg);
        node.setQualifiedName(pkg.equals("(default)") ? simpleName : pkg + "." + simpleName);

        if (type.isClassOrInterfaceDeclaration()) {
            ClassOrInterfaceDeclaration cid = type.asClassOrInterfaceDeclaration();
            node.setKind(cid.isInterface() ? "INTERFACE" : "CLASS");
            cid.getExtendedTypes().stream().findFirst()
                    .ifPresent(t -> node.setExtendsType(t.getNameAsString()));
            node.setImplementsTypes(
                    cid.getImplementedTypes().stream()
                            .map(implementedType -> implementedType.getNameAsString())
                            .collect(Collectors.toList())
            );
        } else if (type.isEnumDeclaration()) {
            node.setKind("ENUM");
        } else if (type.isRecordDeclaration()) {
            node.setKind("RECORD");
        } else {
            node.setKind("OTHER");
        }

        List<FieldDeclaration> fields = type.findAll(FieldDeclaration.class).stream()
                .filter(f -> f.getParentNode().orElse(null) == type)
                .collect(Collectors.toList());
        List<MethodDeclaration> methods = type.findAll(MethodDeclaration.class).stream()
                .filter(m -> m.getParentNode().orElse(null) == type)
                .collect(Collectors.toList());

        node.setFieldCount(fields.size());
        node.setMethodCount(methods.size());

        type.getRange().ifPresent(r -> node.setLinesOfCode(r.getLineCount()));

        int complexity = 1; // base complexity
        ComplexityVisitor visitor = new ComplexityVisitor();
        type.accept(visitor, null);
        complexity += visitor.decisionPoints;
        node.setCyclomaticComplexity(complexity);

        // Approximate "depends on" edges: any simple type name referenced in
        // field types, method return/parameter types, and object creation
        // expressions inside this type.
        Set<String> referenced = new LinkedHashSet<>();
        type.findAll(ClassOrInterfaceType.class).forEach(t -> referenced.add(t.getNameAsString()));
        referenced.remove(simpleName);
        node.setDependsOn(new ArrayList<>(referenced));

        return node;
    }

    private ArchitectureGraph buildGraph(List<ClassNode> nodes) {
        ArchitectureGraph graph = new ArchitectureGraph();
        graph.setClasses(nodes);

        Map<String, Integer> classesPerPackage = new TreeMap<>();
        Map<String, Long> locPerPackage = new TreeMap<>();
        // simple-name -> owning package, used to resolve dependsOn edges to package edges
        Map<String, String> simpleNameToPackage = new HashMap<>();
        for (ClassNode n : nodes) {
            simpleNameToPackage.putIfAbsent(n.getSimpleName(), n.getPackageName());
        }

        for (ClassNode n : nodes) {
            classesPerPackage.merge(n.getPackageName(), 1, Integer::sum);
            locPerPackage.merge(n.getPackageName(), (long) n.getLinesOfCode(), Long::sum);
        }

        Map<String, Integer> edgeWeights = new LinkedHashMap<>();
        for (ClassNode n : nodes) {
            for (String dep : n.getDependsOn()) {
                String targetPkg = simpleNameToPackage.get(dep);
                if (targetPkg == null || targetPkg.equals(n.getPackageName())) {
                    continue; // unknown external type or intra-package reference - skip for a legible graph
                }
                String key = n.getPackageName() + "->" + targetPkg;
                edgeWeights.merge(key, 1, Integer::sum);
            }
        }

        List<ArchitectureGraph.PackageEdge> edges = edgeWeights.entrySet().stream()
                .map(e -> {
                    String[] parts = e.getKey().split("->");
                    return new ArchitectureGraph.PackageEdge(parts[0], parts[1], e.getValue());
                })
                // keep the graph readable: only the strongest inter-package couplings
                .sorted((a, b) -> Integer.compare(b.getWeight(), a.getWeight()))
                .limit(150)
                .collect(Collectors.toList());

        graph.setClassesPerPackage(classesPerPackage);
        graph.setLocPerPackage(locPerPackage);
        graph.setPackageDependencies(edges);
        return graph;
    }

    /** Counts branching constructs as a lightweight McCabe cyclomatic-complexity proxy. */
    private static class ComplexityVisitor extends VoidVisitorAdapter<Void> {
        int decisionPoints = 0;

        @Override
        public void visit(IfStmt n, Void arg) {
            decisionPoints++;
            super.visit(n, arg);
        }

        @Override
        public void visit(ForStmt n, Void arg) {
            decisionPoints++;
            super.visit(n, arg);
        }

        @Override
        public void visit(ForEachStmt n, Void arg) {
            decisionPoints++;
            super.visit(n, arg);
        }

        @Override
        public void visit(WhileStmt n, Void arg) {
            decisionPoints++;
            super.visit(n, arg);
        }

        @Override
        public void visit(DoStmt n, Void arg) {
            decisionPoints++;
            super.visit(n, arg);
        }

        @Override
        public void visit(SwitchEntry n, Void arg) {
            decisionPoints++;
            super.visit(n, arg);
        }

        @Override
        public void visit(CatchClause n, Void arg) {
            decisionPoints++;
            super.visit(n, arg);
        }

        @Override
        public void visit(ConditionalExpr n, Void arg) {
            decisionPoints++;
            super.visit(n, arg);
        }

        @Override
        public void visit(BinaryExpr n, Void arg) {
            if (n.getOperator() == BinaryExpr.Operator.AND || n.getOperator() == BinaryExpr.Operator.OR) {
                decisionPoints++;
            }
            super.visit(n, arg);
        }
    }
}
