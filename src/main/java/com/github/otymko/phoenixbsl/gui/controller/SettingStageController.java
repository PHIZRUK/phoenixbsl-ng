package com.github.otymko.phoenixbsl.gui.controller;

import com.github.otymko.phoenixbsl.model.Configuration;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

@Getter
@Slf4j
public class SettingStageController {

  private Configuration configuration;

  @FXML
  private CheckBox usePathToJarBSLLS;

  @FXML
  private TextField pathToJava;

  @FXML
  private TextField pathToBSLLS;

  @FXML
  private Label labelVersion;

  @FXML
  private Hyperlink linkPathToLogs;

  @FXML
  private Button btnSaveSetting;

  @FXML
  private Button btnBrowseJava;

  @FXML
  private Button btnBrowseBSLLS;

  @FXML
  private Button btnBrowseConfig;

  @FXML
  private CheckBox useCustomBSLLSConfiguration;

  @FXML
  private TextField pathToBSLLSConfiguration;

  @FXML
  private CheckBox useGroupIssuesBySeverity;

  @FXML
  private CheckBox darkTheme;

  @FXML
  private TextField project;

  public void setConfiguration(Configuration configuration) {
    this.configuration = configuration;
  }

  @FXML
  private void handleSelectUsePathToJarBSLLSAction(ActionEvent event) {
    configuration.setUsePathToJarBSLLS(usePathToJarBSLLS.isSelected());
  }

  @FXML
  private void handlePathToJavaAction(ActionEvent event) {
    configuration.setPathToJava(pathToJava.getText());
  }

  @FXML
  private void handlePathToBSLLSAction(ActionEvent event) {
    configuration.setPathToBSLLS(pathToBSLLS.getText());
  }

  @FXML
  private void handleSelectUseCustomBSLLSConfiguration(ActionEvent event) {
    configuration.setUseCustomBSLLSConfiguration(useCustomBSLLSConfiguration.isSelected());
  }

  @FXML
  private void handlePathToBSLLSConfiguration(ActionEvent event) {
    configuration.setPathToBSLLSConfiguration(pathToBSLLSConfiguration.getText());
  }

  @FXML
  private void handleProject(ActionEvent event) {
    configuration.setProject(project.getText());
  }

}
