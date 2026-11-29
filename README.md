# MetroMate: Dubai Metro & Bus Route Planner

CS F213 (OOP) mini project. A JavaFX desktop app that finds the best route between any
two Dubai Metro stations, counts transfers and fare zones, prices the
trip by Nol card type, charges the card, and saves the trip to a SQLite database.
Covers all 53 Dubai Metro stations (Red + Green Line) and RTA bus route 320.

![Planner](docs/screenshot-planner.png)

## Run it (macOS)

Needs **Java 17+** and **Maven**.

```bash
# one-time setup (skip if `java -version` already shows 17+ and `mvn -v` works)
brew install openjdk@17 maven
echo 'export PATH="/opt/homebrew/opt/openjdk@17/bin:$PATH"' >> ~/.zshrc && source ~/.zshrc

cd dubai-route-planner

mvn javafx:run                       # GUI
mvn test                             # unit tests
mvn -q compile exec:java             # console (menu) version
mvn -q compile exec:java -Dexec.args="'Al Qusais' 'Dubai Mall'"   # quick route in terminal
```

The first run downloads JavaFX, SQLite JDBC and JUnit (a few minutes, needs internet).

**IntelliJ:** File → Open → select `pom.xml` → Maven panel → Plugins → javafx → `javafx:run`.
If you run a main class directly, use `com.routeplanner.ui.Launcher`, not `MainApp`.

## Features

- Shortest route with **Dijkstra**, in two modes: *Fastest* / *Fewest transfers*
- Transfer detection at interchanges (Union, BurJuman, Centrepoint for bus 320), including the
  change at National Paints between the Expo 2020 and Life Pharmacy branches
- Each leg says which way to ride (\"towards Expo 2020 or Life Pharmacy\")
- Fare by **zones touched** × **card type** (Silver / Gold / Student-Blue at 50 % off)
- **Daily cap** (AED 14, Silver and Blue/Student cards, as reported by Dubizzle 2026; RTA does not publish one): later trips that day are charged only up to the cap
- Old station names still work (`GGICO`, `UAE Exchange`, `Al Khail`, `Rashidiya`, ...)
- Interactive **map** drawn from real lat/long: auto-zooms to the route, scroll to zoom,
  drag to pan, left-click a station = From, right-click = To
- Nol cards: create, top up, pay; balance stored in SQLite
- Trip history with totals; export any trip to a `.txt` file (`exports/` folder)
- Console version of the whole app (`ConsoleApp`)

## OOP concepts → where they are

| Concept | Where |
|---|---|
| Abstract class + inheritance | `Station` → `MetroStation`, `BusStop`; `Card` → `SilverCard`, `GoldCard`, `StudentCard` |
| Polymorphism (overriding) | `Card.calculateFare()`; `StudentCard` overrides it to apply the 50 % discount; `Station.getTypeLabel()` |
| Interfaces | `Routable` (route strategy), `FareCalculable`, `Exportable` (with a **default method** `exportTo`) |
| Custom exceptions (hierarchy) | `TransitException` ← `StationNotFoundException`, `NoRouteException`, `InsufficientBalanceException`, `InvalidAmountException`, `DataLoadException` |
| File handling | `CsvLoader` reads 4 CSV files; `Exportable.exportTo` writes trip summaries |
| Database (JDBC) | `DatabaseManager`: SQLite, `PreparedStatement` for every statement that takes values, upsert, aggregate query for the daily cap |
| GUI | JavaFX: `TabPane`, `TableView`, `ComboBox`, `Canvas` (custom-drawn map), dialogs |
| Collections & generics | `HashMap` adjacency list, `PriorityQueue` in Dijkstra, `LinkedHashSet` for zones |
| Encapsulation | private fields + getters (the fare table is `protected` for subclasses); `Card` balance changes only via `deduct()` / `topUp()` |
| Multithreading | `MainApp` loads data on a background `Task`; `PlannerView` runs route searches on a daemon `ExecutorService` thread; `DatabaseManager` methods are `synchronized` |
| Enums, records, factory | `CardType`, `RouteMode` (enum with fields), `Line`/`TripRecord` records, `CardFactory` |
| Unit tests | `src/test/java`: JUnit 5 for routing, aliases, exceptions, fares, daily cap |

## How the routing works

Each graph node is a **(station, line)** pair, so "Union on the Red Line" and "Union on the
Green Line" are separate nodes joined by a *transfer edge*. Dijkstra adds a penalty for
every transfer edge: 8 min in *Fastest* mode, 1000 in *Fewest transfers* mode. That is how
the algorithm can count and minimise line changes, which plain station nodes cannot do.

Fare = row for the card type in `fares.csv`, picked by number of distinct zones on the path
(1 zone / 2 zones / 3+ zones).

## Design diagrams

UML use case, class, flowchart, architecture and ER diagrams are in `docs/uml/`.

## Package structure

```
com.routeplanner
├── model/        Station, MetroStation, BusStop, Card (+3 subclasses), Route, RouteLeg, Journey, ...
├── graph/        Routable, TransitGraph, RouteFinder (Dijkstra)
├── data/         CsvLoader, TransitNetwork, DatabaseManager
├── service/      PlannerService (all business logic the UI calls)
├── exceptions/   TransitException + 5 subclasses
├── ui/           MainApp, PlannerView, MapView, CardsView, HistoryView, Dialogs, Launcher
├── AppContext    wires everything together
└── ConsoleApp    terminal version
resources/data/   stations.csv, lines.csv, connections.csv, fares.csv
```

## Data notes (verified Nov 2026)

| Data | Status | Source |
|---|---|---|
| 53 metro stations, order, codes (R11–R76, G11–G30) | Verified | RTA, Wikipedia, Gulf News |
| Current names incl. 2025–26 renames (Al Garhoud, Al Fardan Exchange, Life Pharmacy, National Paints, InsuranceMarket.ae, **Garmin** – Sept 2026) | Verified; old names kept as aliases | Gulf News, The National, RTA |
| Red Line runs as **two services** (Centrepoint–Expo 2020, Centrepoint–Life Pharmacy) splitting at National Paints | Verified (since Apr 2024) | Wikipedia / RTA |
| Interchanges: Union, BurJuman (Red–Green); Centrepoint (metro–bus 320) | Verified | RTA |
| Station fare zones (metro) | From RTA zone list published by Gulf News, cross-checked with Dubai Online | |
| Fares: Silver 3 / 5 / 7.50, Gold 6 / 10 / 15, Blue 3 / 5 / 7.50 (student 50 % off) | Verified 2026 | RTA, Gulf News |
| Daily cap AED 14 (Silver and Blue) | Modelled from Dubizzle (2026); RTA does not publish a cap | Dubizzle |
| Travel times | **Estimated**: distance-based, scaled so Red Line end-to-end = 74 min and Green = 46 min (RTA figures) | RTA |
| Change time | 8 min (walk + average wait), assumption | |
| **Bus 320** (Centrepoint → Dubai Silicon Oasis → Dubai Academic City) | Real RTA route; stop list simplified to 3 stops, ~50 min | Gulf News, Bayut |
| Bus 320 stop **zones** (Silicon Oasis, Academic City) | **Not verified**, set to zone 5. Check the RTA zone map | |
| Coordinates | Approximate (only used to draw the map) | |

Fare note: some tourist guides quote AED 7.50 for Airport → Dubai Mall. By RTA's zone list,
Airport Terminal 1 is zone 5 and Burj Khalifa/Dubai Mall is zone 6, i.e. two adjacent zones
= AED 5.00 on Silver, which is what the app charges.

- To edit data without recompiling, copy `src/main/resources/data` to a `data/` folder next
  to `pom.xml`. Files there override the built-in ones.
- The database lives at `~/.dubai-route-planner/planner.db`. Delete it to reset to the three
  demo cards.

## Credits

Fonts: Inter and Manrope, bundled in `src/main/resources/fonts`, both under the SIL Open Font License (license files included).

## Future work

Full RTA bus network and Dubai Tram (DMCC / Sobha Realty interchanges), live arrival times from the RTA API, Blue Line (2029),
cheapest-route mode, accessibility (step-free) routing, and a mobile version.
