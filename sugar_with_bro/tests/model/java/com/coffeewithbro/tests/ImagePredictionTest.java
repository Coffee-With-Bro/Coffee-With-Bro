package com.coffeewithbro.tests;

import com.coffeewithbro.coffee_with_bro.ml.AslPredictor;
import org.junit.jupiter.api.*;

import javax.imageio.ImageIO;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ImagePredictionTest {
    private final Path suite = Path.of("").toAbsolutePath();
    private final Path model = suite.resolve("../coffee_with_bro/models/asl_cnn_model.zip").normalize();
    private final Path labels = model.resolveSibling("labels.txt");
    private final Path metadata = model.resolveSibling("asl_cnn_model.zip.training.properties");
    private final Path fixtures = suite.resolve("tests/fixtures");
    private final Path output = suite.resolve("target/model-tests");
    private final List<String> results = new ArrayList<>();
    private final Map<Path, String> originals = new LinkedHashMap<>();
    private AslPredictor predictor;
    private int correct, total;

    private static String sha256(Path file) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file)));
    }

    @BeforeAll
    void loadExistingModelForInferenceOnly() throws Exception {
        Files.createDirectories(output);
        for (Path file : List.of(model, labels, metadata)) originals.put(file, sha256(file));
        predictor = new AslPredictor(model.toFile(), labels.toFile());
        System.out.println("IMAGE TESTS: backend=" + predictor.backendName() + " modelSha256=" + originals.get(model));
        System.out.println("image | expected | predicted | confidence | result");
        results.add("image,expected,predicted,confidence,result");
    }

    @TestFactory
    Stream<DynamicTest> classifyHeldOutImages() throws Exception {
        var rows = Files.readAllLines(fixtures.resolve("cases.tsv"));
        assertEquals(37, rows.size(), "Exactly 36 image cases plus a header required");
        var expectedLabels = new HashSet<String>();
        for (String row : rows.subList(1, rows.size())) {
            var fields = row.split("\t");
            assertTrue(expectedLabels.add(fields[1]), "Duplicate class in fixture manifest");
        }
        assertEquals(new HashSet<>(Files.readAllLines(labels)), expectedLabels);
        return rows.stream().skip(1).map(row -> {
            String[] fields = row.split("\t");
            String file = fields[0], expected = fields[1], digest = fields[2];
            return DynamicTest.dynamicTest("image=" + file + " expected=" + expected, () -> {
                total++;
                Path imagePath = fixtures.resolve("images").resolve(file);
                assertEquals(digest, sha256(imagePath), "Fixture content changed");
                var image = ImageIO.read(imagePath.toFile());
                assertNotNull(image, "Image must decode");
                var actual = predictor.predict(image);
                boolean passed = expected.equals(actual.label());
                if (passed) correct++;
                String status = passed ? "PASS" : "FAIL";
                System.out.printf(Locale.ROOT, "%s | %s | %s | %.6f | %s%n",
                        file, expected, actual.label(), actual.confidence(), status);
                results.add(String.format(Locale.ROOT, "%s,%s,%s,%.9f,%s",
                        file, expected, actual.label(), actual.confidence(), status));
                Files.write(output.resolve("predictions.csv"), results);
                assertTrue(Double.isFinite(actual.confidence()) && actual.confidence() >= 0 && actual.confidence() <= 1,
                        "Confidence must be finite and between zero and one");
                assertEquals(expected, actual.label(), "Image " + file + ", confidence=" + actual.confidence());
            });
        });
    }

    @AfterAll
    void reportAndVerifyModelWasNotModified() throws Exception {
        try {
            if (predictor != null) predictor.close();
        } finally {
            String summary = String.format(Locale.ROOT,
                    "Images: %d, correct: %d, incorrect: %d, accuracy: %.2f%%%n",
                    total, correct, total - correct, total == 0 ? 0 : correct * 100.0 / total);
            System.out.print(summary);
            Files.writeString(output.resolve("summary.txt"), summary);
            for (var original : originals.entrySet()) {
                assertEquals(original.getValue(), sha256(original.getKey()), "Model/labels/metadata must remain unchanged");
            }
            System.out.println("Model, labels and metadata SHA-256 unchanged.");
        }
    }
}
