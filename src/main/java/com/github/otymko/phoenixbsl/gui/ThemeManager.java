package com.github.otymko.phoenixbsl.gui;

import atlantafx.base.theme.PrimerDark;
import atlantafx.base.theme.PrimerLight;
import javafx.application.Application;

public final class ThemeManager {
  private ThemeManager() {
  }

  public static void applyTheme(boolean darkTheme) {
    var stylesheet = darkTheme
      ? new PrimerDark().getUserAgentStylesheet()
      : new PrimerLight().getUserAgentStylesheet();
    Application.setUserAgentStylesheet(stylesheet);
  }
}
