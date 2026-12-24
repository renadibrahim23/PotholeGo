# PotholeGo project report

The report presents the platform's features, modules, data model, design patterns, and representative user experiences. `main.tex` is the LaTeX source, `images/` contains the cover, ERD, and figures, and `diagrams/` contains Mermaid diagram sources.

The screenshot handoff is in `SCREENSHOT_GUIDE.md`. It lists the visual examples and filenames that correspond to the screenshot slots in the report.

Build the PDF from this directory with:

```powershell
latexmk -pdf -interaction=nonstopmode main.tex
```

Mermaid figures can be regenerated with Mermaid CLI (`mmdc`). Render at 3x scale for crisp figures. The Proxy pattern has separate diagrams for address-search caching and notification rate-limiting:

```powershell
mmdc -i diagrams\proxy.mmd -o images\diagrams\proxy.png -e png -s 3
mmdc -i diagrams\notification-proxy.mmd -o images\diagrams\notification-proxy.png -e png -s 3
```
