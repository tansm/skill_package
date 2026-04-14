package com.codelife.skillpack;

import com.codelife.skillpack.exception.SkillPackException;
import com.codelife.skillpack.model.SkillMetadata;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Maven ecosystem package descriptor generator.
 * Generates pom.xml and assembly.xml under workDir/maven/.
 */
public class MavenGenerator implements EcosystemGenerator {

    @Override
    public Path generate(SkillMetadata metadata, List<Path> fileList, Path workDir)
            throws SkillPackException {
        Path mavenDir = workDir.resolve("maven");
        try {
            Files.createDirectories(mavenDir);
            writePomXml(mavenDir, metadata);
            writeAssemblyXml(mavenDir, fileList);
        } catch (IOException e) {
            throw new SkillPackException("Failed to generate Maven files: " + e.getMessage(), e);
        }
        return mavenDir;
    }

    private void writePomXml(Path mavenDir, SkillMetadata metadata) throws IOException {
        String content = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                + "<project xmlns=\"http://maven.apache.org/POM/4.0.0\"\n"
                + "         xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\"\n"
                + "         xsi:schemaLocation=\"http://maven.apache.org/POM/4.0.0 "
                + "http://maven.apache.org/xsd/maven-4.0.0.xsd\">\n"
                + "  <modelVersion>4.0.0</modelVersion>\n"
                + "  <groupId>" + escapeXml(metadata.group()) + "</groupId>\n"
                + "  <artifactId>" + escapeXml(metadata.name()) + "</artifactId>\n"
                + "  <version>" + escapeXml(metadata.version()) + "</version>\n"
                + "  <packaging>pom</packaging>\n"
                + "  <description>" + escapeXml(metadata.description()) + "</description>\n"
                + "  <build>\n"
                + "    <plugins>\n"
                + "      <plugin>\n"
                + "        <artifactId>maven-assembly-plugin</artifactId>\n"
                + "        <configuration>\n"
                + "          <descriptors><descriptor>assembly.xml</descriptor></descriptors>\n"
                + "          <appendAssemblyId>true</appendAssemblyId>\n"
                + "        </configuration>\n"
                + "        <executions>\n"
                + "          <execution>\n"
                + "            <phase>package</phase>\n"
                + "            <goals><goal>single</goal></goals>\n"
                + "          </execution>\n"
                + "        </executions>\n"
                + "      </plugin>\n"
                + "    </plugins>\n"
                + "  </build>\n"
                + "</project>\n";
        Files.writeString(mavenDir.resolve("pom.xml"), content, StandardCharsets.UTF_8);
    }

    private void writeAssemblyXml(Path mavenDir, List<Path> fileList) throws IOException {
        StringBuilder fileSets = new StringBuilder();
        for (Path file : fileList) {
            fileSets.append("      <file>" + escapeXml(file.toString().replace('\\', '/')) + "</file>\n");
        }

        String content = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                + "<assembly xmlns=\"http://maven.apache.org/ASSEMBLY/2.2.0\"\n"
                + "          xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\"\n"
                + "          xsi:schemaLocation=\"http://maven.apache.org/ASSEMBLY/2.2.0 "
                + "http://maven.apache.org/xsd/assembly-2.2.0.xsd\">\n"
                + "  <id>skill</id>\n"
                + "  <formats>\n"
                + "    <format>zip</format>\n"
                + "  </formats>\n"
                + "  <includeBaseDirectory>false</includeBaseDirectory>\n"
                + "  <fileSets>\n"
                + "    <fileSet>\n"
                + "      <directory>${project.basedir}/../../</directory>\n"
                + "      <includes>\n"
                + fileSets
                + "      </includes>\n"
                + "      <outputDirectory>/</outputDirectory>\n"
                + "    </fileSet>\n"
                + "  </fileSets>\n"
                + "</assembly>\n";
        Files.writeString(mavenDir.resolve("assembly.xml"), content, StandardCharsets.UTF_8);
    }

    private String escapeXml(String value) {
        return value
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }
}
