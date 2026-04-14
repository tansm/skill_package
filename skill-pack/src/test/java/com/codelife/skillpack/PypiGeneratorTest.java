package com.codelife.skillpack;

import com.codelife.skillpack.model.SkillMetadata;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PypiGeneratorTest {

    private final PypiGenerator generator = new PypiGenerator();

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

    // ── Directory structure ──────────────────────────────────────────────────

    @Test
    void generate_returnsPypiSubDirectory() throws IOException {
        Path result = generator.generate(sampleMetadata(), List.of(), tempDir);
        assertEquals(tempDir.resolve("pypi"), result);
        assertTrue(Files.isDirectory(result));
    }

    @Test
    void generate_createsPythonPackageDirectory_withCorrectName() throws IOException {
        // Requirement 5.1, 5.6: com.codelife.myai + tan-report-creator
        // → codelife_myai_tan_report_creator
        generator.generate(sampleMetadata(), List.of(), tempDir);
        Path packageDir = tempDir.resolve("pypi/codelife_myai_tan_report_creator");
        assertTrue(Files.isDirectory(packageDir),
                "Python package directory should be codelife_myai_tan_report_creator");
    }

    // ── File structure copying ───────────────────────────────────────────────

    @Test
    void generate_createsFileStructureInsidePackageDir() throws IOException {
        // Requirement 5.2: copy fileList into package dir preserving relative paths
        List<Path> fileList = List.of(
                Path.of("SKILL.md"),
                Path.of("templates/report.md"),
                Path.of("themes/default.css")
        );
        generator.generate(sampleMetadata(), fileList, tempDir);
        Path packageDir = tempDir.resolve("pypi/codelife_myai_tan_report_creator");
        assertTrue(Files.exists(packageDir.resolve("SKILL.md")));
        assertTrue(Files.exists(packageDir.resolve("templates/report.md")));
        assertTrue(Files.exists(packageDir.resolve("themes/default.css")));
    }

    // ── __init__.py ──────────────────────────────────────────────────────────

    @Test
    void generate_createsInitPy() throws IOException {
        generator.generate(sampleMetadata(), List.of(), tempDir);
        assertTrue(Files.exists(tempDir.resolve("pypi/codelife_myai_tan_report_creator/__init__.py")));
    }

    @Test
    void initPy_containsVersion() throws IOException {
        // Requirement 5.3
        generator.generate(sampleMetadata(), List.of(), tempDir);
        String content = Files.readString(
                tempDir.resolve("pypi/codelife_myai_tan_report_creator/__init__.py"));
        assertTrue(content.contains("__version__ = \"1.9.0\""),
                "__init__.py should contain __version__");
    }

    @Test
    void initPy_containsSkillDir() throws IOException {
        // Requirement 5.3
        generator.generate(sampleMetadata(), List.of(), tempDir);
        String content = Files.readString(
                tempDir.resolve("pypi/codelife_myai_tan_report_creator/__init__.py"));
        assertTrue(content.contains("SKILL_DIR = Path(__file__).parent"),
                "__init__.py should contain SKILL_DIR");
        assertTrue(content.contains("from pathlib import Path"),
                "__init__.py should import Path");
    }

    // ── pyproject.toml ───────────────────────────────────────────────────────

    @Test
    void generate_createsPyprojectToml() throws IOException {
        generator.generate(sampleMetadata(), List.of(), tempDir);
        assertTrue(Files.exists(tempDir.resolve("pypi/pyproject.toml")));
    }

    @Test
    void pyprojectToml_packageName_usesHyphens() throws IOException {
        // Requirement 5.4, 5.6: PyPI package name = codelife-myai-tan-report-creator
        generator.generate(sampleMetadata(), List.of(), tempDir);
        String toml = Files.readString(tempDir.resolve("pypi/pyproject.toml"));
        assertTrue(toml.contains("name = \"codelife-myai-tan-report-creator\""),
                "pyproject.toml name should be codelife-myai-tan-report-creator");
    }

    @Test
    void pyprojectToml_containsVersion() throws IOException {
        // Requirement 5.4
        generator.generate(sampleMetadata(), List.of(), tempDir);
        String toml = Files.readString(tempDir.resolve("pypi/pyproject.toml"));
        assertTrue(toml.contains("version = \"1.9.0\""),
                "pyproject.toml should contain version");
    }

    @Test
    void pyprojectToml_containsDescription() throws IOException {
        // Requirement 5.4
        generator.generate(sampleMetadata(), List.of(), tempDir);
        String toml = Files.readString(tempDir.resolve("pypi/pyproject.toml"));
        assertTrue(toml.contains("description = \"A skill for creating reports\""),
                "pyproject.toml should contain description");
    }

    @Test
    void pyprojectToml_containsBuildSystem() throws IOException {
        generator.generate(sampleMetadata(), List.of(), tempDir);
        String toml = Files.readString(tempDir.resolve("pypi/pyproject.toml"));
        assertTrue(toml.contains("[build-system]"), "pyproject.toml should have [build-system]");
        assertTrue(toml.contains("setuptools>=61"), "pyproject.toml should require setuptools>=61");
        assertTrue(toml.contains("setuptools.backends.legacy:build"),
                "pyproject.toml should set build-backend");
    }

    @Test
    void pyprojectToml_containsPackageData() throws IOException {
        // Requirement 5.7
        generator.generate(sampleMetadata(), List.of(), tempDir);
        String toml = Files.readString(tempDir.resolve("pypi/pyproject.toml"));
        assertTrue(toml.contains("[tool.setuptools.package-data]"),
                "pyproject.toml should have package-data section");
        assertTrue(toml.contains("\"**/*\""),
                "pyproject.toml package-data should include all files");
    }

    @Test
    void pyprojectToml_containsEntryPoint() throws IOException {
        // Requirement 5.5: entry-point key=name, value={python_package_name}:SKILL_DIR
        generator.generate(sampleMetadata(), List.of(), tempDir);
        String toml = Files.readString(tempDir.resolve("pypi/pyproject.toml"));
        assertTrue(toml.contains("[project.entry-points.\"agent-skills\"]"),
                "pyproject.toml should have agent-skills entry-points");
        assertTrue(toml.contains("tan-report-creator = \"codelife_myai_tan_report_creator:SKILL_DIR\""),
                "entry-point should map skill name to python package SKILL_DIR");
    }

    // ── Idempotency ──────────────────────────────────────────────────────────

    @Test
    void generate_idempotent_overwritesExistingFiles() throws IOException {
        SkillMetadata metadata = sampleMetadata();
        List<Path> fileList = List.of(Path.of("SKILL.md"));

        generator.generate(metadata, fileList, tempDir);
        String toml1 = Files.readString(tempDir.resolve("pypi/pyproject.toml"));
        String init1 = Files.readString(
                tempDir.resolve("pypi/codelife_myai_tan_report_creator/__init__.py"));

        generator.generate(metadata, fileList, tempDir);
        String toml2 = Files.readString(tempDir.resolve("pypi/pyproject.toml"));
        String init2 = Files.readString(
                tempDir.resolve("pypi/codelife_myai_tan_report_creator/__init__.py"));

        assertEquals(toml1, toml2, "Repeated generation should produce identical pyproject.toml");
        assertEquals(init1, init2, "Repeated generation should produce identical __init__.py");
    }
}
