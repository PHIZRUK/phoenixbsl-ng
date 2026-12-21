package com.github.otymko.phoenixbsl.logic;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.otymko.phoenixbsl.PhoenixCore;
import com.github.otymko.phoenixbsl.model.Configuration;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

@Slf4j
public class PhoenixContext {
  public static final String BSL_CONFIGURATION_NAME = ".bsl-language-server.json";
  public static final String DEFAULT_PROJECT_NAME = "Базовый проект";
  public static final String PORTABLE_FLAG_FILE = "portable.flag";
  private final PhoenixCore core;
  @Getter
  private final Path basePathApp = resolveBasePathApp();
  @Getter
  private final Path pathToFolderLog = createPathToLog();
  @Getter
  private final Path pathToConfiguration = createPathToConfiguration();
  @Getter
  private final Path pathToBSLConfigurationDefault = Path.of(basePathApp.toString(), BSL_CONFIGURATION_NAME);

  public PhoenixContext(PhoenixCore core) {
    this.core = core;
  }

  public void initConfiguration() {
    var fileConfiguration = getPathToConfiguration().toFile();
    Configuration configuration;
    if (!fileConfiguration.exists()) {
      configuration = Configuration.create();
      writeConfiguration(configuration, fileConfiguration);
    } else {
      configuration = Configuration.create(fileConfiguration);
    }
    core.setConfiguration(configuration);
  }

  public void writeConfiguration(Configuration configuration, File fileConfiguration) {
    ObjectMapper mapper = new ObjectMapper();
    try {
      mapper.writeValue(fileConfiguration, configuration);
    } catch (IOException e) {
      LOGGER.error("Не удалось записать конфигурацию в файл.", e);
    }
  }

  public void writeConfiguration(Configuration configuration) {
    writeConfiguration(configuration, getPathToConfiguration().toFile());
  }

  public String getProjectName() {
    var projectName = core.getConfiguration().getProject();
    if (projectName.isEmpty()) {
      projectName = PhoenixContext.DEFAULT_PROJECT_NAME;
    }
    return projectName;
  }

  private static Path resolveBasePathApp() {
    var customHome = System.getProperty("phoenix.home");
    if (customHome != null && !customHome.isBlank()) {
      var candidate = Path.of(customHome).toAbsolutePath().normalize();
      if (ensureWritableDir(candidate)) {
        return candidate;
      }
    }

    var cwd = Path.of("").toAbsolutePath().normalize();
    if (Files.exists(cwd.resolve(PORTABLE_FLAG_FILE))) {
      var portableData = cwd.resolve("data");
      if (ensureWritableDir(portableData)) {
        return portableData;
      }
    }

    var userHomePath = Path.of(System.getProperty("user.home"), PhoenixCore.APPLICATION_NAME).toAbsolutePath();
    userHomePath.toFile().mkdirs();
    return userHomePath;
  }

  private static boolean ensureWritableDir(Path dir) {
    try {
      Files.createDirectories(dir);
      return Files.isWritable(dir);
    } catch (Exception e) {
      LOGGER.warn("Каталог {} недоступен для записи, используется профиль пользователя", dir, e);
      return false;
    }
  }

  private Path createPathToLog() {
    var path = Path.of(basePathApp.toString(), "logs").toAbsolutePath();
    path.toFile().mkdirs();
    return path;
  }

  private Path createPathToConfiguration() {
    var path = Path.of(basePathApp.toString(), "Configuration.json").toAbsolutePath();
    path.getParent().toFile().mkdirs();
    return path;
  }

}
