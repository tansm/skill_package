package com.codelife.skillpack;

import com.codelife.skillpack.model.SkillMetadata;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class NpmGeneratorTest {

    private final NpmGenerator generator = new NpmGenerator();

    @TempDir
    Path tempDir;

    private SkillMetadata sampleMetadata() {
        return new SkillMetadata(
                "tan-report-creator",
                "1.9.0",
                "com.codelife.myai",
                "A skill for creating reports"
        );
    }

    @Test
    void generate_returnsNpmSubDirectory() throws IOException {
        Path result = generator.generate(sampleMetadata(), List.of(), tempDir);
        assertEquals(tempDir.resolve("npm"), result);
        assertTrue(Files.isDirectory(result));
    }

    @Test
    void generate_createsPackageJson() throws IOException {
        generator.generate(sampleMetadata(), List.of(), tempDir);
        assertTrue(Files.exists(tempDir.resolve("npm/package.json")));
    }

    @Test
    void packageJson_nameField_usesNpmScopeAndSkillName() throws IOException {
        // Requirement 4.1, 4.4: group=com.codelife.myai, name=tan-report-creator
        // → name should be @codelife-myai/tan-report-creator
        generator.generate(sampleMetadata(), List.of(), tempDir);
        String json = Files.readString(tempDir.resolve("npm/package.json"));
        assertTrue(json.contains("\"@codelife-myai/tan-report-creator\""),
                "package.json name should be @codelife-myai/tan-report-creator");
    }

    @Test
    void packageJson_versionField() throws IOException {
        // Requirement 4.2
        generator.generate(sampleMetadata(), List.of(), tempDir);
        String json = Files.readString(tempDir.resolve("npm/package.json"));
        assertTrue(json.contains("\"version\": \"1.9.0\""),
                "package.json should contain version 1.9.0");
    }

    @Test
    void packageJson_descriptionField() throws IOException {
        // Requirement 4.2
        generator.generate(sampleMetadata(), List.of(), tempDir);
        String json = Files.readString(tempDir.resolve("npm/package.json"));
        assertTrue(json.contains("\"description\": \"A skill for creating reports\""),
                "package.json should contain description");
    }

    @Test
    void packageJson_filesArray_containsAllPaths() throws IOException {
        // Requirement 4.3
        List<Path> fileList = List.of(
                Path.of("SKILL.md"),
                Path.of("templates/report.md"),
                Path.of("themes/default.css")
        );
        generator.generate(sampleMetadata(), fileList, tempDir);
        String json = Files.readString(tempDir.resolve("npm/package.json"));
        assertTrue(json.contains("\"SKILL.md\""), "files array should contain SKILL.md");
        assertTrue(json.contains("\"templates/report.md\""), "files array should contain templates/report.md");
        assertTrue(json.contains("\"themes/default.css\""), "files array should contain themes/default.css");
    }

    @Test
    void generate_idempotent_overwritesExistingFile() throws IOException {
        SkillMetadata metadata = sampleMetadata();
        List<Path> fileList = List.of(Path.of("SKILL.md"));

        generator.generate(metadata, fileList, tempDir);
        String json1 = Files.readString(tempDir.resolve("npm/package.json"));

        generator.generate(metadata, fileList, tempDir);
        String json2 = Files.readString(tempDir.resolve("npm/package.json"));

        assertEquals(json1, json2, "Repeated generation should produce identical package.json");
    }
}
