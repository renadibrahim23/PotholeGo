# PotholeGo project report

The report presents the platform's features, modules, data model, design patterns, and representative user experiences. `main.tex` is the LaTeX source, `images/` contains the cover, ERD, and figures, and `diagrams/` contains Mermaid diagram sources.

The screenshot handoff is in `SCREENSHOT_GUIDE.md`. It lists the visual examples and filenames that correspond to the screenshot slots in the report.

Build the PDF from this directory with:

```powershell
latexmk -pdf -interaction=nonstopmode main.tex
```

Mermaid figures can be regenerated with Mermaid CLI (`mmdc`). For example:

```powershell
mmdc -i diagrams\factory.mmd -o images\diagrams\factory.png -e png
mmdc -i ..\docs\class-diagrams\reports\09-observer.mmd -o images\diagrams\observer.png -e png
```
