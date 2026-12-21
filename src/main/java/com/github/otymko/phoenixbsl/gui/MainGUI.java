package com.github.otymko.phoenixbsl.gui;

import com.github.otymko.phoenixbsl.PhoenixCore;
import com.github.otymko.phoenixbsl.gui.controller.SettingStageController;
import com.github.otymko.phoenixbsl.gui.stage.IssuesStage;
import com.github.otymko.phoenixbsl.logic.event.EventListener;
import com.github.otymko.phoenixbsl.logic.event.EventManager;
import com.github.otymko.phoenixbsl.model.Configuration;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.lsp4j.Diagnostic;

import java.awt.*;
import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Objects;

@Slf4j
public class MainGUI implements EventListener {
  private IssuesStage issuesStage;
  private Stage settingStage;

  private SettingStageController controllerStages;

  public MainGUI(Stage mainStage) {
    initIssuesStage(mainStage);
    initializeEvents();
  }

  @Override
  public void showIssuesStage() {
    showIssuesStageImpl();
  }

  @Override
  public void updateIssues(List<Diagnostic> diagnostics) {
    showIssuesStageImpl();
    Platform.runLater(() -> issuesStage.updateIssues(diagnostics));
  }

  @Override
  public void showSettingStage() {
    Platform.runLater(() -> {
      try {
        startSettingStage();
      } catch (IOException e) {
        LOGGER.error("Не удалось запустить SettingStage", e);
      }
    });
  }

  public void initIssuesStage(Stage owner) {
    issuesStage = new IssuesStage(owner);
    issuesStage.setIconified(true);
    issuesStage.show();
  }

  private void initializeEvents() {
    EventManager eventManager = PhoenixCore.getInstance().getEventManager();
    eventManager.subscribe(EventManager.EVENT_UPDATE_ISSUES, this);
    eventManager.subscribe(EventManager.SHOW_ISSUE_STAGE, this);
    eventManager.subscribe(EventManager.SHOW_SETTING_STAGE, this);
  }

  private void showIssuesStageImpl() {
    Platform.runLater(() -> {
        if (!issuesStage.isShowing()) {
          initIssuesStage(new Stage());
        }
        issuesStage.setIconified(false);
        issuesStage.requestFocus();
        issuesStage.toFront();
      }
    );
  }

  private void startSettingStage() throws IOException {

    if (settingStage != null && settingStage.isShowing()) {
      Platform.runLater(() -> {
        settingStage.setIconified(false);
        settingStage.toFront();
        settingStage.show();
      });
      return;
    }

    settingStage = new Stage();
    settingStage.setResizable(true);
    settingStage.setMinWidth(620);
    settingStage.setMinHeight(520);
    settingStage.setTitle("Настройки Phoenix BSL NG");
    var iconStream = PhoenixCore.class.getResourceAsStream("/phoenix.png");
    if (iconStream != null) {
      settingStage.getIcons().add(new Image(iconStream));
    }

    FXMLLoader loader = new FXMLLoader(PhoenixCore.class.getResource("/SettingStage.fxml"));
    Parent root = loader.load();

    controllerStages = loader.getController();
    controllerStages.setConfiguration(PhoenixCore.getInstance().getConfiguration());

    var scene = new Scene(root, 680, 580);
    var themeUrl = Objects.requireNonNull(PhoenixCore.class.getResource("/theme.css")).toExternalForm();
    scene.getStylesheets().add(themeUrl);
    settingStage.setScene(scene);

    var pathToLog = PhoenixCore.getInstance().getPathToLogs();

    var link = controllerStages.getLinkPathToLogs();
    link.setText(pathToLog.toString());

    link.setOnAction(event -> {
      if (Desktop.isDesktopSupported()) {
        var desktop = Desktop.getDesktop();
        try {
          desktop.open(pathToLog.toFile());
        } catch (IOException e) {
          LOGGER.error("Не удалось открыть каталог с логами", e);
        }
      }
    });

    controllerStages.getBtnBrowseJava().setOnAction(e ->
      chooseFile(settingStage, "Выберите java.exe", controllerStages.getPathToJava(),
        new FileChooser.ExtensionFilter("Java Executable", "java.exe", "java", "*")));
    controllerStages.getBtnBrowseBSLLS().setOnAction(e ->
      chooseFile(settingStage, "Выберите BSL Language Server", controllerStages.getPathToBSLLS(),
        new FileChooser.ExtensionFilter("BSL LS (*.jar, *.exe)", "*.jar", "*.exe"),
        new FileChooser.ExtensionFilter("Все файлы", "*.*")));
    controllerStages.getBtnBrowseConfig().setOnAction(e ->
      chooseFile(settingStage, "Выберите .bsl-language-server.json", controllerStages.getPathToBSLLSConfiguration(),
        new FileChooser.ExtensionFilter("JSON", "*.json"),
        new FileChooser.ExtensionFilter("Все файлы", "*.*")));

    fillSettingValueFromConfiguration(PhoenixCore.getInstance().getConfiguration());

    var btnSaveSetting = controllerStages.getBtnSaveSetting();
    btnSaveSetting.setOnAction(event -> {
      processSaveSettings();
      ThemeManager.applyTheme(PhoenixCore.getInstance().getConfiguration().isDarkTheme());
      settingStage.close();
      PhoenixCore.getInstance().restartBSLLS();
    });

    controllerStages.getLabelVersion().setText(PhoenixCore.getInstance().getVersionBSLLS());

    settingStage.show();

  }

  private static void chooseFile(Stage owner, String title, TextField target, FileChooser.ExtensionFilter... filters) {
    FileChooser chooser = new FileChooser();
    chooser.setTitle(title);
    if (filters != null && filters.length > 0) {
      chooser.getExtensionFilters().addAll(filters);
    }
    var current = target.getText();
    if (current != null && !current.isBlank()) {
      var f = new File(current).getAbsoluteFile();
      if (f.getParentFile() != null && f.getParentFile().exists()) {
        chooser.setInitialDirectory(f.getParentFile());
      }
    }
    var selected = chooser.showOpenDialog(owner);
    if (selected != null) {
      target.setText(selected.getAbsolutePath());
    }
  }

  private void processSaveSettings() {

    var configuration = PhoenixCore.getInstance().getConfiguration();

    configuration.setUsePathToJarBSLLS(controllerStages.getUsePathToJarBSLLS().isSelected());
    configuration.setPathToJava(controllerStages.getPathToJava().getText());
    configuration.setPathToBSLLS(controllerStages.getPathToBSLLS().getText());
    configuration.setUseCustomBSLLSConfiguration(controllerStages.getUseCustomBSLLSConfiguration().isSelected());
    configuration.setPathToBSLLSConfiguration(controllerStages.getPathToBSLLSConfiguration().getText());
    configuration.setUseGroupIssuesBySeverity(controllerStages.getUseGroupIssuesBySeverity().isSelected());
    configuration.setDarkTheme(controllerStages.getDarkTheme().isSelected());
    configuration.setProject(controllerStages.getProject().getText());

    PhoenixCore.getInstance().getContext().writeConfiguration(configuration);
  }

  private void fillSettingValueFromConfiguration(Configuration configuration) {

    controllerStages.getUsePathToJarBSLLS().setSelected(configuration.isUsePathToJarBSLLS());
    controllerStages.getPathToJava().setText(configuration.getPathToJava());
    controllerStages.getPathToBSLLS().setText(configuration.getPathToBSLLS());
    controllerStages.getUseCustomBSLLSConfiguration().setSelected(configuration.isUseCustomBSLLSConfiguration());
    controllerStages.getPathToBSLLSConfiguration().setText(configuration.getPathToBSLLSConfiguration());
    controllerStages.getUseGroupIssuesBySeverity().setSelected(configuration.isUseGroupIssuesBySeverity());
    controllerStages.getDarkTheme().setSelected(configuration.isDarkTheme());
    controllerStages.getProject().setText(configuration.getProject());

  }

}
