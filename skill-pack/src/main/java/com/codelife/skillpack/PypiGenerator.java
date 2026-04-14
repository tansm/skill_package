package com.codelife.skillpack;

import com.codelife.skillpack.exception.SkillPackException;
import com.codelife.skillpack.model.SkillMetadata;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * PyPI ecosystem build directory generator.
 * Creates a Python package directory under workDir/pypi/, generating __init__.py
 * and pyproject.toml (requirements 5.1–5.7).
 */
public class PypiGenerator implements EcosystemGenerator {

    private final GroupConverter groupConverter = new GroupConverter();

    @Override
    public Path generate(SkillMetadata metadata, List<Path> fileList, Path workDir)
            throws SkillPackException {
        Path pypiDir = workDir.resolve("pypi");
        try {
            Files.createDirectories(pypiDir);

            String pythonPackageName = derivePythonPackageName(metadata);
            Path packageDir = pypiDir.resolve(pythonPackageName);
            Files.createDirectories(packageDir);

            copyFileStructure(fileList, packageDir);
            writeInitPy(packageDir, metadata);
            writePyprojectToml(pypiDir, metadata, pythonPackageName);
        } catch (IOException e) {
            throw new SkillPackException("Failed to generate PyPI files: " + e.getMessage(), e);
        }
        return pypiDir;
    }

    /**
     * Derives the Python package directory name:
     * {group_prefix}_{skill_name_underscored}
     * e.g. com.codelife.myai + tan-report-creator → codelife_myai_tan_report_creator
     */
    private String derivePythonPackageName(SkillMetadata metadata) {
        String groupPrefix = groupConverter.toPypiPrefix(metadata.group()).replace('-', '_');
        String skillNameUnderscored = metadata.name().replace('-', '_');
        return groupPrefix + "_" + skillNameUnderscored;
    }

    /**
     * Derives the PyPI package name (used in pyproject.toml):
     * {group_prefix}-{skill_name}
     * e.g. codelife-myai-tan-report-creator
     */
    private String derivePypiPackageName(SkillMetadata metadata) {
        String groupPrefix = groupConverter.toPypiPrefix(metadata.group());
        return groupPrefix + "-" + metadata.name();
    }

    /**
     * Creates the directory structure for each file in fileList inside packageDir.
     * Creates empty placeholder files to represent the skill file structure (req 5.2).
     */
    private void copyFileStructure(List<Path> fileList, Path packageDir) throws IOException {
        for (Path relativePath : fileList) {
            Path target = packageDir.resolve(relativePath);
            Files.createDirectories(target.getParent());
            if (!Files.exists(target)) {
                Files.createFile(target);
            }
        }
    }

    /**
     * Generates __init__.py with __version__ and SKILL_DIR (req 5.3).
     */
    private void writeInitPy(Path packageDir, SkillMetadata metadata) throws IOException {
        String content = "\"\"\"Skill: " + metadata.name() + "\"\"\"\n"
                + "__version__ = \"" + metadata.version() + "\"\n"
                + "\n"
                + "from pathlib import Path\n"
                + "SKILL_DIR = Path(__file__).parent\n"
                + "\"\"\"Directory containing the Skill content files.\"\"\"\n";
        Files.writeString(packageDir.resolve("__init__.py"), content, StandardCharsets.UTF_8);
    }

    /**
     * Generates pyproject.toml with build-system, project, package-data, entry-points (req 5.4, 5.5, 5.7).
     */
    private void writePyprojectToml(Path pypiDir, SkillMetadata metadata, String pythonPackageName)
            throws IOException {
        String pypiPackageName = derivePypiPackageName(metadata);
        String content = "[build-system]\n"
                + "requires = [\"setuptools>=61\"]\n"
                + "build-backend = \"setuptools.backends.legacy:build\"\n"
                + "\n"
                + "[project]\n"
                + "name = \"" + pypiPackageName + "\"\n"
                + "version = \"" + metadata.version() + "\"\n"
                + "description = \"" + metadata.description() + "\"\n"
                + "\n"
                + "[tool.setuptools.packages.find]\n"
                + "where = [\".\"]\n"
                + "\n"
                + "[tool.setuptools.package-data]\n"
                + "\"*\" = [\"**/*\"]\n"
                + "\n"
                + "[project.entry-points.\"agent-skills\"]\n"
                + metadata.name() + " = \"" + pythonPackageName + ":SKILL_DIR\"\n";
        Files.writeString(pypiDir.resolve("pyproject.toml"), content, StandardCharsets.UTF_8);
    }
}
