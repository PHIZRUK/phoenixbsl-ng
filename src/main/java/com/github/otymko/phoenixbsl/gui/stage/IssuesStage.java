package com.github.otymko.phoenixbsl.gui.stage;

import com.github.otymko.phoenixbsl.PhoenixCore;
import com.github.otymko.phoenixbsl.gui.controller.IssueStageController;
import com.github.otymko.phoenixbsl.logic.PhoenixAPI;
import com.github.otymko.phoenixbsl.logic.utils.IssueHelper;
import com.github.otymko.phoenixbsl.model.Issue;
import com.github.otymko.phoenixbsl.model.ProjectSetting;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Control;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TextField;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeTableCell;
import javafx.scene.control.TreeTableColumn;
import javafx.scene.control.TreeTableView;
import javafx.scene.image.Image;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.text.Text;
import javafx.stage.Stage;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.DiagnosticSeverity;

import java.awt.*;
import java.net.URI;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Slf4j
public class IssuesStage extends Stage {
  private static final String BSLLS_DOCS_BASE = "https://1c-syntax.github.io/bsl-language-server/diagnostics/";
  private static final Map<DiagnosticSeverity, String> SEVERITY_TO_STRING = createSeverityToStringMap();

  private final ObservableList<Issue> allIssues = FXCollections.observableArrayList();
  private final TreeTableView<Issue> tree;
  private final ComboBox<ProjectSetting> project;
  private final TextField search;

  private int countError = 0;
  private int countWarning = 0;
  private int countInfo = 0;

  private final Label labelError;
  private final Label labelWarning;
  private final Label labelInfo;

  @SneakyThrows
  public IssuesStage() {
    FXMLLoader loader = new FXMLLoader(PhoenixCore.class.getResource("/IssuesStage.fxml"));
    Parent root = loader.load();
    IssueStageController localController = loader.getController();

    Scene scene = new Scene(root, 760, 800);
    var themeUrl = Objects.requireNonNull(PhoenixCore.class.getResource("/theme.css")).toExternalForm();
    scene.getStylesheets().add(themeUrl);
    setScene(scene);

    var iconStream = PhoenixCore.class.getResourceAsStream("/phoenix.png");
    if (iconStream != null) {
      getIcons().add(new Image(iconStream));
    }
    this.setTitle("Phoenix BSL NG v. " + PhoenixCore.getInstance().getVersionApp());

    tree = localController.getIssuesTree();
    initTreeTable();

    labelError = localController.getLabelError();
    labelWarning = localController.getLabelWarning();
    labelInfo = localController.getLabelInfo();

    project = localController.getProject();
    project.getItems().setAll(PhoenixCore.getInstance().getConfiguration().getProjects());
    project.setPromptText("Выберите проект");
    project.getSelectionModel().select(PhoenixCore.getInstance().getProject());
    project.setOnAction(event ->
      PhoenixCore.getInstance().updateProject(project.getSelectionModel().getSelectedItem()));

    search = localController.getSearch();
    search.textProperty().addListener((o, oldVal, newVal) -> rebuildTree(newVal));

    updateIndicators();
  }

  public IssuesStage(Stage ownerStage) {
    this();
    initOwner(ownerStage);
  }

  private void initTreeTable() {
    tree.setPlaceholder(new Label("Замечаний нет"));

    TreeTableColumn<Issue, String> sourceColumn = new TreeTableColumn<>("Источник");
    sourceColumn.setPrefWidth(75);
    sourceColumn.setMinWidth(65);
    sourceColumn.setMaxWidth(95);
    sourceColumn.setCellValueFactory(param -> new SimpleStringProperty(getSafeValue(param.getValue(), Issue::getSource)));

    TreeTableColumn<Issue, String> typeColumn = new TreeTableColumn<>("Тип");
    typeColumn.setPrefWidth(120);
    typeColumn.setMinWidth(100);
    typeColumn.setMaxWidth(140);
    typeColumn.setCellValueFactory(param -> {
      var item = param.getValue();
      if (item == null || item.getValue() == null) {
        return new SimpleStringProperty("");
      }
      var issue = item.getValue();
      if (issue.getStartLine() < 0) {
        return new SimpleStringProperty(issue.getDescription());
      }
      return new SimpleStringProperty(SEVERITY_TO_STRING.getOrDefault(issue.getSeverity(), ""));
    });

    TreeTableColumn<Issue, String> codeColumn = new TreeTableColumn<>("Код");
    codeColumn.setPrefWidth(150);
    codeColumn.setMinWidth(100);
    codeColumn.setMaxWidth(220);
    codeColumn.setCellValueFactory(param -> new SimpleStringProperty(getSafeValue(param.getValue(), Issue::getCode)));

    TreeTableColumn<Issue, String> descriptionColumn = new TreeTableColumn<>("Описание");
    descriptionColumn.setPrefWidth(340);
    descriptionColumn.setCellFactory(param -> {
      TreeTableCell<Issue, String> cell = new TreeTableCell<>();
      Text text = new Text();
      cell.setGraphic(text);
      cell.setPrefHeight(Control.USE_COMPUTED_SIZE);
      text.textProperty().bind(cell.itemProperty());
      text.wrappingWidthProperty().bind(descriptionColumn.widthProperty().subtract(12));
      cell.setStyle("-fx-text-fill: -fx-text-inner-color;");
      return cell;
    });
    descriptionColumn.setCellValueFactory(param -> {
      var item = param.getValue();
      if (item == null || item.getValue() == null || item.getValue().getStartLine() < 0) {
        return new SimpleStringProperty("");
      }
      return new SimpleStringProperty(item.getValue().getDescription());
    });

    TreeTableColumn<Issue, String> positionColumn = new TreeTableColumn<>("Стр.");
    positionColumn.setId("positionColumn");
    positionColumn.setPrefWidth(65);
    positionColumn.setMinWidth(55);
    positionColumn.setMaxWidth(80);
    positionColumn.setCellValueFactory(param -> {
      var item = param.getValue();
      if (item == null || item.getValue() == null) {
        return new SimpleStringProperty("");
      }
      var issue = item.getValue();
      if (issue.getStartLine() < 0) {
        return new SimpleStringProperty(String.valueOf(item.getChildren().size()));
      }
      return new SimpleStringProperty(String.valueOf(issue.getStartLine()));
    });

    tree.setShowRoot(false);
    tree.setMaxWidth(Double.MAX_VALUE);
    tree.getColumns().setAll(sourceColumn, typeColumn, codeColumn, descriptionColumn, positionColumn);

    tree.setContextMenu(createContextMenu());

    tree.setOnMouseClicked(event -> {
      if (event.getClickCount() != 2) {
        return;
      }
      var item = tree.getSelectionModel().getSelectedItem();
      if (item != null && item.getValue() != null && item.getValue().getStartLine() > 0) {
        PhoenixAPI.gotoLineModule(item.getValue().getStartLine(), PhoenixCore.getInstance().getTextEditor().getFocusForm());
      }
    });
  }

  private ContextMenu createContextMenu() {
    var openDocs = new MenuItem("Открыть документацию BSL LS");
    openDocs.setOnAction(event -> {
      var issue = getSelectedIssue();
      if (issue == null || issue.getCode().isEmpty()) {
        return;
      }
      try {
        if (Desktop.isDesktopSupported()) {
          Desktop.getDesktop().browse(URI.create(BSLLS_DOCS_BASE + issue.getCode() + "/"));
        }
      } catch (Exception e) {
        LOGGER.error("Не удалось открыть документацию диагностики {}", issue.getCode(), e);
      }
    });

    var copyDisableSnippet = new MenuItem("Копировать // BSLLS:<Код>-off");
    copyDisableSnippet.setOnAction(event -> {
      var issue = getSelectedIssue();
      if (issue == null || issue.getCode().isEmpty()) {
        return;
      }
      copyToClipboard("// BSLLS:" + issue.getCode() + "-off");
    });

    var copyDescription = new MenuItem("Копировать описание");
    copyDescription.setOnAction(event -> {
      var issue = getSelectedIssue();
      if (issue == null) {
        return;
      }
      var text = issue.getCode().isEmpty()
        ? issue.getDescription()
        : "[" + issue.getCode() + "] " + issue.getDescription();
      copyToClipboard(text);
    });

    return new ContextMenu(openDocs, copyDisableSnippet, copyDescription);
  }

  private Issue getSelectedIssue() {
    var item = tree.getSelectionModel().getSelectedItem();
    if (item == null || item.getValue() == null || item.getValue().getStartLine() < 0) {
      return null;
    }
    return item.getValue();
  }

  private static void copyToClipboard(String value) {
    var content = new ClipboardContent();
    content.putString(value);
    Clipboard.getSystemClipboard().setContent(content);
  }

  private static String getSafeValue(TreeItem<Issue> item, java.util.function.Function<Issue, String> getter) {
    if (item == null || item.getValue() == null || item.getValue().getStartLine() < 0) {
      return "";
    }
    var val = getter.apply(item.getValue());
    return val == null ? "" : val;
  }

  public void updateIssues(List<Diagnostic> diagnostics) {
    var textEditor = PhoenixCore.getInstance().getTextEditor();
    var selection = textEditor.getSelection();

    countError = 0;
    countWarning = 0;
    countInfo = 0;
    allIssues.clear();

    diagnostics.stream()
      .filter(diagnostic -> IssueHelper.checkDiagnosticBySelection(diagnostic, selection))
      .forEach(diagnostic -> {
        var issue = IssueHelper.createIssue(diagnostic);
        allIssues.add(issue);
        calcCounters(diagnostic);
      });

    FXCollections.sort(allIssues, Comparator.comparingInt(Issue::getStartLine));
    updateIndicators();
    rebuildTree(search.getText());

    this.toFront();
    this.setIconified(false);
  }

  private void rebuildTree(String filter) {
    var filterLower = filter == null ? "" : filter.trim().toLowerCase();
    List<Issue> filtered = allIssues.stream()
      .filter(issue -> filterLower.isEmpty()
        || issue.getDescription().toLowerCase().contains(filterLower)
        || issue.getCode().toLowerCase().contains(filterLower)
        || issue.getSource().toLowerCase().contains(filterLower)
        || SEVERITY_TO_STRING.getOrDefault(issue.getSeverity(), "").toLowerCase().contains(filterLower)
        || issue.getLocation().toLowerCase().contains(filterLower))
      .collect(Collectors.toList());

    TreeItem<Issue> rootItem = new TreeItem<>();
    rootItem.setExpanded(true);

    if (PhoenixCore.getInstance().getConfiguration().isUseGroupIssuesBySeverity()) {
      Map<DiagnosticSeverity, TreeItem<Issue>> groups = new LinkedHashMap<>();
      for (DiagnosticSeverity sev : List.of(
        DiagnosticSeverity.Error,
        DiagnosticSeverity.Warning,
        DiagnosticSeverity.Information,
        DiagnosticSeverity.Hint)) {
        Issue groupHeader = new Issue();
        groupHeader.setStartLine(-1);
        groupHeader.setSeverity(sev);
        groupHeader.setDescription(SEVERITY_TO_STRING.getOrDefault(sev, sev.name()));
        TreeItem<Issue> groupItem = new TreeItem<>(groupHeader);
        groupItem.setExpanded(true);
        groups.put(sev, groupItem);
      }
      for (Issue issue : filtered) {
        var sev = issue.getSeverity() == null ? DiagnosticSeverity.Hint : issue.getSeverity();
        groups.get(sev).getChildren().add(new TreeItem<>(issue));
      }
      for (TreeItem<Issue> groupItem : groups.values()) {
        if (!groupItem.getChildren().isEmpty()) {
          rootItem.getChildren().add(groupItem);
        }
      }
    } else {
      for (Issue issue : filtered) {
        rootItem.getChildren().add(new TreeItem<>(issue));
      }
    }

    tree.setRoot(rootItem);
    tree.refresh();
  }

  private void updateIndicators() {
    labelError.setText("Ошибки: " + countError);
    labelWarning.setText("Предупреждения: " + countWarning);
    labelInfo.setText("Инфо: " + countInfo);
  }

  private void calcCounters(Diagnostic diagnostic) {
    if (diagnostic.getSeverity() == DiagnosticSeverity.Error) {
      countError++;
    } else if (diagnostic.getSeverity() == DiagnosticSeverity.Warning) {
      countWarning++;
    } else {
      countInfo++;
    }
  }

  private static Map<DiagnosticSeverity, String> createSeverityToStringMap() {
    Map<DiagnosticSeverity, String> map = new EnumMap<>(DiagnosticSeverity.class);
    map.put(DiagnosticSeverity.Error, "Ошибка");
    map.put(DiagnosticSeverity.Information, "Информация");
    map.put(DiagnosticSeverity.Hint, "Подсказка");
    map.put(DiagnosticSeverity.Warning, "Предупреждение");
    return map;
  }

}
