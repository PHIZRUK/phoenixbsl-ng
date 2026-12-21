package com.github.otymko.phoenixbsl.gui.controller;

import com.github.otymko.phoenixbsl.model.Issue;
import com.github.otymko.phoenixbsl.model.ProjectSetting;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.TreeTableView;
import lombok.Getter;

@Getter
public class IssueStageController {

  @FXML
  private TreeTableView<Issue> issuesTree;

  @FXML
  private ComboBox<ProjectSetting> project;

  @FXML
  private TextField search;

  @FXML
  private Label labelError;

  @FXML
  private Label labelWarning;

  @FXML
  private Label labelInfo;

}
