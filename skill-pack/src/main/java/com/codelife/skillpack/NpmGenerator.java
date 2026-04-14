package com.codelife.skillpack;

import com.codelife.skillpack.exception.SkillPackException;
import com.codelife.skillpack.model.SkillMetadata;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * npm ecosystem package descriptor generator.
 * Generates package.json under workDir/npm/ (requirements 4.1–4.4).
 */
public class NpmGenerator implements EcosystemGenerator {

    private final GroupConverter groupConverter = new GroupConverter();

    @Override
    public Path generate(SkillMetadata metadata, List<Path> fileList, Path workDir)
            throws SkillPackException {
        Path npmDir = workDir.resolve("npm");
        try {
            Files.createDirectories(npmDir);
            writePackageJson(npmDir, metadata, fileList);
        } catch (IOException e) {
            throw new SkillPackException("Failed to generate npm files: " + e.getMessage(), e);
        }
        return npmDir;
    }

    private void writePackageJson(Path npmDir, SkillMetadata metadata, List<Path> fileList)
            throws IOException {
        String scope = groupConverter.toNpmScope(metadata.group());
        String packageName = scope + "/" + metadata.name();

        StringBuilder files = new StringBuilder();
        for (int i = 0; i < fileList.size(); i++) {
            files.append("    ").append(jsonString(fileList.get(i).toString().replace('\\', '/')));
            if (i < fileList.size() - 1) {
                files.append(",");
            }
            files.append("\n");
        }

        String content = "{\n"
                + "  \"name\": " + jsonString(packageName) + ",\n"
                + "  \"version\": " + jsonString(metadata.version()) + ",\n"
                + "  \"description\": " + jsonString(metadata.description()) + ",\n"
                + "  \"files\": [\n"
                + files
                + "  ]\n"
                + "}\n";

        Files.writeString(npmDir.resolve("package.json"), content, StandardCharsets.UTF_8);
    }

    private String jsonString(String value) {
        return "\"" + value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t")
                + "\"";
    }
}
