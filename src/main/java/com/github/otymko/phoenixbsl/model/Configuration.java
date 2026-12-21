package com.github.otymko.phoenixbsl.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.otymko.phoenixbsl.logic.PhoenixContext;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import static com.fasterxml.jackson.databind.MapperFeature.ACCEPT_CASE_INSENSITIVE_ENUMS;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
@Slf4j
public class Configuration {
  public static final String DEFAULT_PATH_TO_BSL_LS = "app/bsl-language-server/bsl-language-server.exe";
  public static final boolean DEFAULT_USE_JAR_BSL_LS = false;
  public static final String DEFAULT_PATH_TO_JAVA = "java";
  public static final boolean DEFAULT_USE_CUSTOM_BSL_LS_CONFIGURATION = false;
  public static final boolean DEFAULT_USE_GROUP_ISSUES_BY_SEVERITY = false;

  private boolean usePathToJarBSLLS;
  private String pathToBSLLS;
  private String pathToJava;
  private boolean useCustomBSLLSConfiguration;
  private String pathToBSLLSConfiguration;
  private boolean useGroupIssuesBySeverity = DEFAULT_USE_GROUP_ISSUES_BY_SEVERITY;
  private boolean darkTheme = false;
  private double windowX = -1;
  private double windowY = -1;
  private double windowWidth = 840;
  private double windowHeight = 760;
  private String project;
  private List<ProjectSetting> projects = new ArrayList<>();

  private Configuration() {
    var bundledJar = java.nio.file.Path.of("app/bsl-language-server/bsl-language-server.jar");
    var bundledExe = java.nio.file.Path.of(DEFAULT_PATH_TO_BSL_LS);
    if (java.nio.file.Files.exists(bundledJar) && !java.nio.file.Files.exists(bundledExe)) {
      setPathToBSLLS("app/bsl-language-server/bsl-language-server.jar");
      setUsePathToJarBSLLS(true);
    } else {
      setPathToBSLLS(DEFAULT_PATH_TO_BSL_LS);
      setUsePathToJarBSLLS(DEFAULT_USE_JAR_BSL_LS);
    }
    setPathToJava(DEFAULT_PATH_TO_JAVA);
    setUseCustomBSLLSConfiguration(DEFAULT_USE_CUSTOM_BSL_LS_CONFIGURATION);
    setPathToBSLLSConfiguration(PhoenixContext.BSL_CONFIGURATION_NAME);
    setUseGroupIssuesBySeverity(DEFAULT_USE_GROUP_ISSUES_BY_SEVERITY);
    setProject(PhoenixContext.DEFAULT_PROJECT_NAME);
  }

  public static Configuration create() {
    return new Configuration();
  }

  public static Configuration create(File configurationFile) {
    Configuration configuration = null;
    if (configurationFile.exists()) {
      ObjectMapper mapper = new ObjectMapper();
      mapper.enable(ACCEPT_CASE_INSENSITIVE_ENUMS);
      try {
        configuration = mapper.readValue(configurationFile, Configuration.class);
      } catch (IOException e) {
        LOGGER.error("Не удалось прочитать файл с конфигурацией приложения", e);
      }
    }

    if (configuration == null) {
      configuration = create();
    }
    return configuration;

  }

}
