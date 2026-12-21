package com.github.otymko.phoenixbsl.gui.stage;

import com.github.otymko.phoenixbsl.PhoenixCore;
import com.github.otymko.phoenixbsl.gui.ThemeManager;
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
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Control;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeTableCell;
import javafx.scene.control.TreeTableColumn;
import javafx.scene.control.TreeTableView;
import javafx.scene.image.Image;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.text.Text;
import javafx.stage.Screen;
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
  private final Button btnThemeToggle;

  private int countError = 0;
  private int countWarning = 0;
  private int countInfo = 0;

  private final ToggleButton filterError;
  private final ToggleButton filterWarning;
  private final ToggleButton filterInfo;
  private final Label labelTotal;

  @SneakyThrows
  public IssuesStage() {
    var config = PhoenixCore.getInstance().getConfiguration();
    ThemeManager.applyTheme(config.isDarkTheme());

    FXMLLoader loader = new FXMLLoader(PhoenixCore.class.getResource("/IssuesStage.fxml"));
    Parent root = loader.load();
    IssueStageController localController = loader.getController();

    double width = config.getWindowWidth() > 400 ? config.getWindowWidth() : 840;
    double height = config.getWindowHeight() > 300 ? config.getWindowHeight() : 760;

    Scene scene = new Scene(root, width, height);
    var themeUrl = Objects.requireNonNull(PhoenixCore.class.getResource("/theme.css")).toExternalForm();
    scene.getStylesheets().add(themeUrl);
    setScene(scene);

    restoreWindowPosition(config.getWindowX(), config.getWindowY(), width, height);
    setOnHiding(event -> saveWindowBounds());

    var iconStream = PhoenixCore.class.getResourceAsStream("/phoenix.png");
    if (iconStream != null) {
      getIcons().add(new Image(iconStream));
    }
    this.setTitle("Phoenix BSL NG v." + PhoenixCore.getInstance().getVersionApp());

    tree = localController.getIssuesTree();
    initTreeTable();

    search = localController.getSearch();
    search.textProperty().addListener((o, oldVal, newVal) -> rebuildTree(newVal));

    filterError = localController.getFilterError();
    filterWarning = localController.getFilterWarning();
    filterInfo = localController.getFilterInfo();
    labelTotal = localController.getLabelTotal();

    filterError.setOnAction(e -> rebuildTree(search.getText()));
    filterWarning.setOnAction(e -> rebuildTree(search.getText()));
    filterInfo.setOnAction(e -> rebuildTree(search.getText()));

    project = localController.getProject();
    project.getItems().setAll(config.getProjects());
    project.setPromptText("Выберите проект");
    project.getSelectionModel().select(PhoenixCore.getInstance().getProject());
    project.setOnAction(event ->
      PhoenixCore.getInstance().updateProject(project.getSelectionModel().getSelectedItem()));

    localController.getBtnClearSearch().setOnAction(e -> search.clear());
    localController.getBtnSettings().setOnAction(e -> PhoenixCore.getInstance().showSettingStage());

    btnThemeToggle = localController.getBtnThemeToggle();
    updateThemeButtonText(config.isDarkTheme());
    btnThemeToggle.setOnAction(e -> toggleTheme());

    updateIndicators(0);
  }

  public IssuesStage(Stage ownerStage) {
    this();
    initOwner(ownerStage);
  }

  private void toggleTheme() {
    var config = PhoenixCore.getInstance().getConfiguration();
    boolean nextDark = !config.isDarkTheme();
    config.setDarkTheme(nextDark);
    ThemeManager.applyTheme(nextDark);
    updateThemeButtonText(nextDark);
    PhoenixCore.getInstance().getContext().writeConfiguration(config);
  }

  private void updateThemeButtonText(boolean darkTheme) {
    btnThemeToggle.setText(darkTheme ? "Светлая" : "Тёмная");
  }

  private void restoreWindowPosition(double x, double y, double width, double height) {
    if (x < 0 || y < 0) {
      return;
    }
    boolean visibleOnAnyScreen = Screen.getScreens().stream()
      .map(Screen::getVisualBounds)
      .anyMatch(bounds -> x + width > bounds.getMinX() + 50
        && x < bounds.getMaxX() - 50
        && y + height > bounds.getMinY() + 50
        && y < bounds.getMaxY() - 50);
    if (visibleOnAnyScreen) {
      setX(x);
      setY(y);
    }
  }

  private void saveWindowBounds() {
    if (isIconified() || getWidth() < 400 || getHeight() < 300) {
      return;
    }
    var config = PhoenixCore.getInstance().getConfiguration();
    config.setWindowX(getX());
    config.setWindowY(getY());
    config.setWindowWidth(getWidth());
    config.setWindowHeight(getHeight());
    PhoenixCore.getInstance().getContext().writeConfiguration(config);
  }

  @SuppressWarnings("unchecked")
  private void initTreeTable() {
    tree.setPlaceholder(new Label("Замечаний нет — нажмите Ctrl+I в модуле Конфигуратора 1С"));

    TreeTableColumn<Issue, String> sourceColumn = new TreeTableColumn<>("Источник");
    sourceColumn.setPrefWidth(78);
    sourceColumn.setMinWidth(65);
    sourceColumn.setMaxWidth(95);
    sourceColumn.setCellValueFactory(param -> new SimpleStringProperty(getSafeValue(param.getValue(), Issue::getSource)));

    TreeTableColumn<Issue, String> typeColumn = new TreeTableColumn<>("Тип");
    typeColumn.setPrefWidth(135);
    typeColumn.setMinWidth(115);
    typeColumn.setMaxWidth(155);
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
    typeColumn.setCellFactory(col -> new TreeTableCell<>() {
      @Override
      protected void updateItem(String item, boolean empty) {
        super.updateItem(item, empty);
        if (empty || item == null || item.isEmpty()) {
          setText(null);
          setGraphic(null);
          return;
        }
        var rowItem = getTableRow() == null ? null : getTableRow().getItem();
        Label badge = new Label(item);
        if (rowItem != null && rowItem.getStartLine() < 0) {
          badge.getStyleClass().add("badge-group");
        } else if (rowItem != null && rowItem.getSeverity() == DiagnosticSeverity.Error) {
          badge.getStyleClass().add("badge-error");
        } else if (rowItem != null && rowItem.getSeverity() == DiagnosticSeverity.Warning) {
          badge.getStyleClass().add("badge-warning");
        } else {
          badge.getStyleClass().add("badge-info");
        }
        setText(null);
        setGraphic(badge);
      }
    });

    TreeTableColumn<Issue, String> codeColumn = new TreeTableColumn<>("Код");
    codeColumn.setPrefWidth(165);
    codeColumn.setMinWidth(110);
    codeColumn.setMaxWidth(240);
    codeColumn.setCellValueFactory(param -> new SimpleStringProperty(getSafeValue(param.getValue(), Issue::getCode)));
    codeColumn.setCellFactory(col -> new TreeTableCell<>() {
      @Override
      protected void updateItem(String item, boolean empty) {
        super.updateItem(item, empty);
        getStyleClass().remove("code-cell");
        if (empty || item == null || item.isEmpty()) {
          setText(null);
        } else {
          setText(item);
          getStyleClass().add("code-cell");
        }
      }
    });

    TreeTableColumn<Issue, String> descriptionColumn = new TreeTableColumn<>("Описание");
    descriptionColumn.setPrefWidth(380);
    descriptionColumn.setCellFactory(param -> {
      TreeTableCell<Issue, String> cell = new TreeTableCell<>();
      Text text = new Text();
      cell.setGraphic(text);
      cell.setPrefHeight(Control.USE_COMPUTED_SIZE);
      text.textProperty().bind(cell.itemProperty());
      text.wrappingWidthProperty().bind(descriptionColumn.widthProperty().subtract(16));
      text.setStyle("-fx-fill: -color-fg-default;");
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
    rebuildTree(search.getText());

    this.toFront();
    this.setIconified(false);
  }

  private boolean matchesSeverityFilter(Issue issue) {
    var sev = issue.getSeverity();
    if (sev == DiagnosticSeverity.Error) {
      return filterError.isSelected();
    }
    if (sev == DiagnosticSeverity.Warning) {
      return filterWarning.isSelected();
    }
    return filterInfo.isSelected();
  }

  private void rebuildTree(String filter) {
    var filterLower = filter == null ? "" : filter.trim().toLowerCase();
    List<Issue> filtered = allIssues.stream()
      .filter(this::matchesSeverityFilter)
      .filter(issue -> filterLower.isEmpty()
        || issue.getDescription().toLowerCase().contains(filterLower)
        || issue.getCode().toLowerCase().contains(filterLower)
        || issue.getSource().toLowerCase().contains(filterLower)
        || SEVERITY_TO_STRING.getOrDefault(issue.getSeverity(), "").toLowerCase().contains(filterLower)
        || issue.getLocation().toLowerCase().contains(filterLower))
      .collect(Collectors.toList());

    updateIndicators(filtered.size());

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

  private void updateIndicators(int visibleCount) {
    filterError.setText("Ошибки: " + countError);
    filterWarning.setText("Предупреждения: " + countWarning);
    filterInfo.setText("Инфо: " + countInfo);
    labelTotal.setText("Показано: " + visibleCount + " / " + allIssues.size());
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
