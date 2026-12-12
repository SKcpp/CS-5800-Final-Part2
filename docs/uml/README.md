# UML diagrams (PlantUML)

Every diagram in the docs is a `.puml` file in this folder; the `.svg` next to it is the rendered image
the docs embed. `style.iuml` holds the shared look and is included by every diagram.

**View or edit in VS Code:** install the "PlantUML" extension (jebbs.plantuml), open a `.puml` file and
press Option+D (Alt+D on Windows) for a live preview. The extension needs Java and Graphviz
(`brew install graphviz`).

**Re-render all images after an edit** (from the project folder):
```bash
brew install plantuml          # once
plantuml -tsvg docs/uml/*.puml
```
