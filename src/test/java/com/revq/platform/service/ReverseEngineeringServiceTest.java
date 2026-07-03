package com.revq.platform.service;

import com.revq.platform.config.RevqProperties;
import com.revq.platform.dto.ArchitectureGraph;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class ReverseEngineeringServiceTest {

    private Path sampleRoot;
    private ReverseEngineeringService service;

    @BeforeEach
    void setUp() throws IOException {
        RevqProperties props = new RevqProperties();
        service = new ReverseEngineeringService(props);

        sampleRoot = Files.createTempDirectory("revq-test-src");
        Path pkgA = sampleRoot.resolve("com/example/orders");
        Path pkgB = sampleRoot.resolve("com/example/payments");
        Files.createDirectories(pkgA);
        Files.createDirectories(pkgB);

        Files.writeString(pkgA.resolve("Order.java"), """
                package com.example.orders;

                import com.example.payments.PaymentProcessor;

                public class Order {
                    private String id;
                    private PaymentProcessor processor;

                    public void checkout(int quantity) {
                        if (quantity > 0) {
                            for (int i = 0; i < quantity; i++) {
                                if (i % 2 == 0 && processor != null) {
                                    processor.charge(i);
                                }
                            }
                        } else {
                            throw new IllegalArgumentException("bad quantity");
                        }
                    }
                }
                """);

        Files.writeString(pkgB.resolve("PaymentProcessor.java"), """
                package com.example.payments;

                public interface PaymentProcessor {
                    void charge(int amount);
                }
                """);
    }

    @AfterEach
    void tearDown() throws IOException {
        Files.walk(sampleRoot)
                .sorted((a, b) -> b.compareTo(a))
                .forEach(p -> p.toFile().delete());
    }

    @Test
    void discoversClassesAcrossPackages() {
        ArchitectureGraph graph = service.analyze(sampleRoot);

        assertThat(graph.getClasses()).hasSize(2);
        assertThat(graph.getClassesPerPackage())
                .containsEntry("com.example.orders", 1)
                .containsEntry("com.example.payments", 1);
    }

    @Test
    void classifiesInterfaceVsClass() {
        ArchitectureGraph graph = service.analyze(sampleRoot);

        long interfaces = graph.getClasses().stream().filter(c -> "INTERFACE".equals(c.getKind())).count();
        long classes = graph.getClasses().stream().filter(c -> "CLASS".equals(c.getKind())).count();

        assertThat(interfaces).isEqualTo(1);
        assertThat(classes).isEqualTo(1);
    }

    @Test
    void computesCyclomaticComplexityAboveBaseline() {
        ArchitectureGraph graph = service.analyze(sampleRoot);

        int orderComplexity = graph.getClasses().stream()
                .filter(c -> c.getSimpleName().equals("Order"))
                .findFirst()
                .orElseThrow()
                .getCyclomaticComplexity();

        // base(1) + if + for + if + && + else-branch's throw doesn't add a point,
        // so we expect strictly more than the base complexity of 1
        assertThat(orderComplexity).isGreaterThan(1);
    }

    @Test
    void derivesPackageLevelDependencyEdge() {
        ArchitectureGraph graph = service.analyze(sampleRoot);

        boolean hasEdge = graph.getPackageDependencies().stream()
                .anyMatch(e -> e.getFromPackage().equals("com.example.orders")
                        && e.getToPackage().equals("com.example.payments"));

        assertThat(hasEdge).isTrue();
    }
}
