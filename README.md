# NutriTrack

NutriTrack is a ScalaFX desktop food journal. Pick a date, log a portion from the food catalog, and see the day's nutrition totals and seven days of activity. This is the independently maintained upgrade of a ScalaFX coursework project.

![Daily journal showing a logged portion and nutrition totals](docs/daily-journal.png)

## Run

Install JDK 21 and sbt, then run from the project folder:

```sh
sbt run
```

The first run downloads ScalaFX, JavaFX and SQLite. Run it from a logged-in desktop session to open the window. Use `sbt test` to run the automated tests.

## Use the journal

- **Daily journal** records a food, portion in grams, and meal for the selected date. The totals panel shows energy, protein, carbs, fat, fiber, sugar and sodium for that day.
- **Food catalog** supports name, category and calorie range filters. Add a custom food using values per 100 g. Removing a food leaves the nutrition recorded in previous entries intact.
- **7-day report** shows logged energy and entry counts for the week ending on the selected date. Bar lengths compare logged days within that week.

Data is saved locally at `~/.nutritrack/journal.sqlite`. To start with a separate journal:

```sh
JAVA_TOOL_OPTIONS="-Dnutritrack.db=/absolute/path/to/journal.sqlite" sbt run
```

The bundled catalog is illustrative sample data inherited from the coursework. The old app kept foods and meal items in memory, so a first run of this version starts with the sample catalog and an empty journal.

## Design

| Area | Responsibility |
| --- | --- |
| `models` | Typed categories and meals, validated input, portion scaling, filters, and totals |
| `database` | SQLite schema, first-run seeds, date range queries, and durable writes |
| `gui` | ScalaFX views, feedback, and controls |

Portion scaling and totals use decimals. The SQLite adapter stores decimal values as text and copies the food name and per-100 g values into each journal row with a single insert. Changes to the catalog can therefore leave old entries and reports consistent.

The test suite covers decimal math, filtering, date boundaries, seed loading, validation, reopening a journal, and deleting a catalog item while preserving its old log entries.
