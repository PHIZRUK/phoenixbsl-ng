package com.github.otymko.phoenixbsl.model;

import lombok.Data;
import org.eclipse.lsp4j.DiagnosticSeverity;

@Data
public class Issue {
  private String source = "";
  private String code = "";
  private String description = "";
  private String location = "";
  private int startLine = 0;
  private DiagnosticSeverity severity = DiagnosticSeverity.Hint;

  @Override
  public String toString() {
    return this.description + " " + this.location;
  }

}
