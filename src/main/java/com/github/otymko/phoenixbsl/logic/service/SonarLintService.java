package com.github.otymko.phoenixbsl.logic.service;

import com.github.otymko.phoenixbsl.model.ProjectSetting;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;

import java.nio.file.Path;

@Slf4j
public class SonarLintService implements Service {
  public static final String SOURCE = "sonarlint";

  @Setter
  private ProjectSetting project;

  @Override
  public void start() {
    LOGGER.info("Устаревший клиент SonarLint (silverbulleters/sonarlint-core) отключён в phoenixbsl-ng; используется BSL Language Server.");
  }

  @Override
  public void stop() {
    // no-op
  }

  @Override
  public void restart() {
    // no-op
  }

  public boolean isAlive() {
    return false;
  }

  public void validate(Path path, String content) {
    // no-op
  }

}
