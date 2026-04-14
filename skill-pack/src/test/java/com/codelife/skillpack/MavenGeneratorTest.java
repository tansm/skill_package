package com.codelife.skillpack;

import com.codelife.skillpack.model.SkillMetadata;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MavenGeneratorTest {

    private final MavenGenerator generator = new MavenGenerator();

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
    void generate_returnsMavenSubDirectory() throws IOException {
        Path result = generator.generate(sampleMetadata(), List.of(), tempDir);
        assertEquals(tempDir.resolve("maven"), result);
        assertTrue(Files.isDirectory(result));
    }

    @Test
    void generate_createsPomXml() throws IOException {
        generator.generate(sampleMetadata(), List.of(), tempDir);
        assertTrue(Files.exists(tempDir.resolve("maven/pom.xml")));
    }

    @Test
    void generate_createsAssemblyXml() throws IOException {
        generator.generate(sampleMetadata(), List.of(), tempDir);
        assertTrue(Files.exists(tempDir.resolve("maven/assembly.xml")));
    }

    @Test
    void pomXml_containsGroupId() throws IOException {
        generator.generate(sampleMetadata(), List.of(), tempDir);
        String pom = Files.readString(tempDir.resolve("maven/pom.xml"));
        assertTrue(pom.contains("<groupId>com.codelife.myai</groupId>"),
                "pom.xml should contain groupId");
    }

    @Test
    void pomXml_containsArtifactId() throws IOException {
        generator.generate(sampleMetadata(), List.of(), tempDir);
        String pom = Files.readString(tempDir.resolve("maven/pom.xml"));
        assertTrue(pom.contains("<artifactId>tan-report-creator</artifactId>"),
                "pom.xml should contain artifactId");
    }

    @Test
    void pomXml_containsVersion() throws IOException {
        generator.generate(sampleMetadata(), List.of(), tempDir);
        String pom = Files.readString(tempDir.resolve("maven/pom.xml"));
        assertTrue(pom.contains("<version>1.9.0</version>"),
                "pom.xml should contain version");
    }

    @Test
    void pomXml_containsPackagingPom() throws IOException {
        generator.generate(sampleMetadata(), List.of(), tempDir);
        String pom = Files.readString(tempDir.resolve("maven/pom.xml"));
        assertTrue(pom.contains("<packaging>pom</packaging>"),
                "pom.xml should have packaging=pom");
    }

    @Test
    void pomXml_containsDescription() throws IOException {
        generator.generate(sampleMetadata(), List.of(), tempDir);
        String pom = Files.readString(tempDir.resolve("maven/pom.xml"));
        assertTrue(pom.contains("<description>A skill for creating reports</description>"),
                "pom.xml should contain description");
    }

    @Test
    void pomXml_containsMavenAssemblyPlugin() throws IOException {
        generator.generate(sampleMetadata(), List.of(), tempDir);
        String pom = Files.readString(tempDir.resolve("maven/pom.xml"));
        assertTrue(pom.contains("maven-assembly-plugin"),
                "pom.xml should reference maven-assembly-plugin");
        assertTrue(pom.contains("<descriptor>assembly.xml</descriptor>"),
                "pom.xml should reference assembly.xml descriptor");
        assertTrue(pom.contains("<appendAssemblyId>true</appendAssemblyId>"),
                "pom.xml should have appendAssemblyId=true (produces classifier=skill)");
    }

    @Test
    void assemblyXml_containsFormatZip() throws IOException {
        generator.generate(sampleMetadata(), List.of(), tempDir);
        String assembly = Files.readString(tempDir.resolve("maven/assembly.xml"));
        assertTrue(assembly.contains("<format>zip</format>"),
                "assembly.xml should have format=zip");
    }

    @Test
    void assemblyXml_containsAllFileListPaths() throws IOException {
        List<Path> fileList = List.of(
                Path.of("SKILL.md"),
                Path.of("templates/report.md"),
                Path.of("themes/default.css")
        );
        generator.generate(sampleMetadata(), fileList, tempDir);
        String assembly = Files.readString(tempDir.resolve("maven/assembly.xml"));
        assertTrue(assembly.contains("SKILL.md"), "assembly.xml should include SKILL.md");
        assertTrue(assembly.contains("templates/report.md"), "assembly.xml should include templates/report.md");
        assertTrue(assembly.contains("themes/default.css"), "assembly.xml should include themes/default.css");
    }

    @Test
    void assemblyXml_emptyFileList_hasNoFileEntries() throws IOException {
        generator.generate(sampleMetadata(), List.of(), tempDir);
        String assembly = Files.readString(tempDir.resolve("maven/assembly.xml"));
        assertTrue(assembly.contains("<fileSet>"), "assembly.xml should still have fileSet element");
        assertFalse(assembly.contains("<file>"), "assembly.xml should have no file entries for empty list");
    }

    @Test
    void generate_idempotent_overwritesExistingFiles() throws IOException {
        SkillMetadata metadata = sampleMetadata();
        List<Path> fileList = List.of(Path.of("SKILL.md"));

        generator.generate(metadata, fileList, tempDir);
        String pom1 = Files.readString(tempDir.resolve("maven/pom.xml"));
        String assembly1 = Files.readString(tempDir.resolve("maven/assembly.xml"));

        generator.generate(metadata, fileList, tempDir);
        String pom2 = Files.readString(tempDir.resolve("maven/pom.xml"));
        String assembly2 = Files.readString(tempDir.resolve("maven/assembly.xml"));

        assertEquals(pom1, pom2, "Repeated generation should produce identical pom.xml");
        assertEquals(assembly1, assembly2, "Repeated generation should produce identical assembly.xml");
    }
}
