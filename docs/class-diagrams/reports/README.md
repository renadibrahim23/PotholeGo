# PotholeGo · Report management

Start with the module overview. Each section links to a separate Mermaid file and includes its complete source. Copy one block at a time into a Mermaid editor, including the configuration between the two lines of dashes.

[Open the illustrated PDF](../../../output/pdf/report-management.pdf)

| View | Editable Mermaid file | Focus |
|---|---|---|
| 00 | [Report management](../3-reports.mmd) | Module overview |
| 01 | [Requests and responses](01-requests.mmd) | Data contracts |
| 02 | [Saving and loading reports](02-persistence.mmd) | JDBC and transactions |
| 03 | [Reports and issue types](03-model.mmd) | Domain model |
| 04 | [Creating the right report type](04-factory.mmd) | Factory Method |
| 05 | [Hazards and photo evidence](05-decorators.mmd) | Decorator |
| 06 | [Calculating urgency](06-urgency.mmd) | Strategy |
| 07 | [Allowed status changes](07-state.mmd) | State |
| 08 | [Assigning individual volunteers](08-assignments.mmd) | Team management |
| 09 | [Status and assignment notifications](09-observer.mmd) | Observer |
| 10 | [Finding and confirming duplicates](10-duplicates.mmd) | Duplicate review |
| 11 | [Finding an address with Photon](11-location-proxy.mmd) | Caching Proxy |
| 12 | [Resident, admin and volunteer dashboards](12-dashboards.mmd) | React component view |
| 13 | [Submitting a report with a photo and pin](13-submission.mmd) | React component view |
| 14 | [How the module is tested](14-tests.mmd) | Test coverage |

## Reading the diagrams

- Gold highlights the main classes or components in a view. The diagrams show selected members. Long parameter types and map generics are shortened.
- A solid line ending in a hollow triangle indicates inheritance. A dashed line ending in a hollow triangle indicates an interface implementation. Other arrows show an association or dependency. A filled diamond indicates ownership and a hollow diamond indicates aggregation.
- `+` means public, `-` private, `#` protected and `~` package access. Record entries represent the values available through their public accessors. Underlining marks static members.
- Views 00 to 11 show Java code in `src/com/community`. The repository also uses the tables marked `table`. Views 12 and 13 use class diagram notation for React function components and JavaScript modules. View 14 shows the automated tests.
- Nested types use short names. `Report.Data` supplies the domain constructor. `Details`, `ReportRow`, `Subtype`, `Decorator` and `DuplicateMatch` belong to `ReportRepository`. The HTTP request and response records belong to `ReportController`. `Place` belongs to `LocationSearch`.

## 00 · Report management

ReportController handles requests, checks permissions and coordinates the work in the Java backend.

The controller creates a repository for each transaction. It keeps one address search proxy across requests. Authorization happens before the controller reads or modifies a report.

The resident list uses mine(). The admin dashboard uses all(). The volunteer page calls assignedToMe().

```mermaid
---
config:
  theme: base
  htmlLabels: false
  themeCSS: "text, tspan, .label, .nodeLabel, .edgeLabel, .label span { font-family: Arial, sans-serif !important; }"
  themeVariables:
    fontFamily: "Arial, sans-serif"
    fontSize: "16px"
    primaryColor: "#EFF5FC"
    primaryTextColor: "#132B49"
    primaryBorderColor: "#4F6D91"
    lineColor: "#435D78"
    secondaryColor: "#E5F5F4"
    tertiaryColor: "#FFFFFF"
    edgeLabelBackground: "#FFFFFF"
  class:
    hideEmptyMembersBox: true
---
classDiagram
    %% Report management
    direction TB
    class ReportController {
        <<RestController>>
        +options(session) Map
        +create(request, session) Summary
        +mine(session) List~Summary~
        +get(id, strategy, session) ReportView
        +update(id, request, session) Summary
        +delete(id, session) void
        +all(session) List~AdminReport~
        +assignedToMe(session) List~VolunteerReport~
        +changeTeam(id, action, request, session) AdminReport
        +changeStatus(id, action, session) Summary
        +linkDuplicate(id, request, session) void
        +unlinkDuplicate(id, duplicateId, session) void
        +locations(q, lat, lon, session) List~Place~
    }
    class AuthController
    class UserRepository
    class DistrictRepository
    class NotificationSender
    class ReportRepository
    class ReportCreator {
        <<interface>>
    }
    class Report
    class LocationSearch {
        <<interface>>
    }
    class ReportPublisher
    class Connections {
        <<interface>>
        +open() Connection
    }
    class DatabaseConnection
    AuthController <.. ReportController : checks access
    UserRepository <-- ReportController : users
    DistrictRepository <-- ReportController : districts
    NotificationSender <-- ReportController : notifications
    LocationSearch <-- ReportController : locationSearch
    ReportController --> Connections
    Connections ..> DatabaseConnection : openConnection
    ReportController ..> ReportRepository : creates
    ReportController ..> ReportCreator : selects
    ReportCreator ..> Report : builds
    ReportController ..> ReportPublisher : publishes changes
    style ReportController fill:#FFF2C8,stroke:#9E6A09,color:#14213E,stroke-width:2px
    style ReportRepository fill:#FFF2C8,stroke:#9E6A09,color:#14213E,stroke-width:2px
```

## 01 · Requests and responses

The form sends one ReportRequest. Each dashboard receives a different view of the saved report.

Summary fields are flattened into the JSON for AdminReport and ReportView. Only admins receive team IDs and duplicate information. The volunteer list omits reporter and photo data.

ReportRequest carries a photo once. The list response stays small because Summary leaves the image out. Opening the detail view retrieves it.

```mermaid
---
config:
  theme: base
  htmlLabels: false
  themeCSS: "text, tspan, .label, .nodeLabel, .edgeLabel, .label span { font-family: Arial, sans-serif !important; }"
  themeVariables:
    fontFamily: "Arial, sans-serif"
    fontSize: "16px"
    primaryColor: "#EFF5FC"
    primaryTextColor: "#132B49"
    primaryBorderColor: "#4F6D91"
    lineColor: "#435D78"
    secondaryColor: "#E5F5F4"
    tertiaryColor: "#FFFFFF"
    edgeLabelBackground: "#FFFFFF"
  class:
    hideEmptyMembersBox: true
---
classDiagram
    %% Requests and responses
    direction TB
    %% The nested records belong to ReportController, except Details and DuplicateMatch in ReportRepository.
    class ReportRequest {
        <<record>>
        +Subtype type
        +Details details
        +Map fields
        +List~Tag~ decorators
        +String photoUrl
    }
    class Summary {
        <<record>>
        +int id
        +Subtype type
        +Details details
        +String status
        +int reporterId
        +OffsetDateTime createdAt
        +OffsetDateTime updatedAt
    }
    class AdminReport {
        <<record>>
        +Summary report
        +List~Integer~ assignedVolunteerIds
        +List~DuplicateMatch~ possibleDuplicates
    }
    class ReportView {
        <<record>>
        +Summary report
        +Map fields
        +List~String~ decorators
        +String photoUrl
        +int urgencyScore
        +List~Integer~ duplicateIds
        +List~Integer~ assignedVolunteerIds
        +List~Integer~ originalIds
        +List~DuplicateMatch~ possibleDuplicates
    }
    class VolunteerReport {
        <<record>>
        +int id
        +Subtype type
        +Details details
        +String status
    }
    class Details {
        <<record>>
        +String title
        +String description
        +int districtId
        +String address
        +BigDecimal latitude
        +BigDecimal longitude
        +int severity
    }
    class Subtype {
        <<enumeration>>
        POTHOLE
        SIDEWALK
        STREETLIGHT
        ACCESSIBILITY
    }
    class DuplicateMatch {
        <<record>>
        +int id
        +String reason
        +Integer distanceMeters
    }
    class Tag {
        <<enumeration>>
        NEAR_SCHOOL
        NEAR_HOSPITAL
        ACCESSIBILITY_HAZARD
        PHOTO_EVIDENCE
    }
    AdminReport --> Summary
    ReportView --> Summary
    AdminReport --> "0..*" DuplicateMatch
    ReportView --> "0..*" DuplicateMatch
    Summary --> Details
    VolunteerReport --> Details
    ReportRequest --> Details
    Summary --> Subtype
    ReportRequest --> Subtype
    VolunteerReport --> Subtype
    ReportRequest --> "0..*" Tag
    style ReportRequest fill:#FFF2C8,stroke:#9E6A09,color:#14213E,stroke-width:2px
    style Summary fill:#FFF2C8,stroke:#9E6A09,color:#14213E,stroke-width:2px
```

## 02 · Saving and loading reports

A single transaction covers the main report, the fields for its issue type and all selected decorators.

DatabaseConnection.openConnection supplies a new JDBC connection. The controller commits or rolls back and closes it. The repository can also manage a complete create operation when called in auto-commit mode.

When an update fails after the report row has changed, rollback restores the previous values for the whole edit.

```mermaid
---
config:
  theme: base
  htmlLabels: false
  themeCSS: "text, tspan, .label, .nodeLabel, .edgeLabel, .label span { font-family: Arial, sans-serif !important; }"
  themeVariables:
    fontFamily: "Arial, sans-serif"
    fontSize: "16px"
    primaryColor: "#EFF5FC"
    primaryTextColor: "#132B49"
    primaryBorderColor: "#4F6D91"
    lineColor: "#435D78"
    secondaryColor: "#E5F5F4"
    tertiaryColor: "#FFFFFF"
    edgeLabelBackground: "#FFFFFF"
  class:
    hideEmptyMembersBox: true
---
classDiagram
    %% Saving and loading reports
    direction TB
    class ReportController {
        -Connections connections
        -transaction(operation) T
        -summary(row) Summary
        -validate(request) void
    }
    class Connections {
        <<interface>>
        +open() Connection
    }
    class Operation {
        <<interface>>
        +run(reports) T
    }
    class DatabaseConnection {
        <<Singleton>>
        +getInstance() DatabaseConnection$
        +openConnection() Connection$
    }
    class Connection {
        <<JDBC>>
        +setAutoCommit(enabled) void
        +commit() void
        +rollback() void
        +close() void
    }
    class ReportRepository {
        -Connection connection
        +loadOrSeedCategories() List~IssueCategory~
        +loadOrSeedStatuses() List~ReportStatus~
        +create(details, categoryId, initialStatusId, reporterId) int
        +create(Details, int, int, int, Subtype, Map, List~Decorator~) int
    +findById(id, forUpdate) Optional~ReportRow~
        +findAll() List~ReportRow~
        +findByReporterId(reporterId) List~ReportRow~
        +update(id, details) boolean
        +updateStatus(id, expectedStatusId, newStatusId) boolean
        +saveSubtype(reportId, subtype, fields) void
        +getSubtype(reportId, subtype) Optional~Map~
        +addDecorator(reportId, type, configuration) void
        +getDecoratorsByReportId(reportId) List~Decorator~
        +removeAllDecorators(reportId) boolean
        +deleteWithDetails(id) boolean
    }
    class ReportRow {
        <<record>>
        +int id
        +Details details
        +int categoryId
        +int statusId
        +int reporterId
        +OffsetDateTime createdAt
        +OffsetDateTime updatedAt
    }
    class Decorator {
        <<record>>
        +String type
        +String configuration
    }
    %% The complete overload also receives subtype, fields and decorators.
    ReportController --> Connections
    ReportController ..> Operation : runs
    ReportController ..> ReportRepository : creates
    Operation ..> ReportRepository : receives
    Connections ..> DatabaseConnection : method reference
    DatabaseConnection ..> Connection : opens
    ReportRepository --> "1" Connection
    ReportRepository ..> ReportRow : maps
    ReportRepository ..> Decorator : stores
    style ReportRepository fill:#FFF2C8,stroke:#9E6A09,color:#14213E,stroke-width:2px
    style Connection fill:#FFF2C8,stroke:#9E6A09,color:#14213E,stroke-width:2px
```

## 03 · Reports and issue types

A report has a resident, a district, an issue category and a status. Each concrete type supplies its own description and base score.

ReportStatus stores the database label. ReportState controls the allowed actions. Report holds a list of duplicates in memory. The controller queries confirmed links separately when building the response.

Base severity comes from IssueCategory. Add 20 for a pothole, 25 for a streetlight, 8 for a sidewalk or 10 for an accessibility report.

```mermaid
---
config:
  theme: base
  htmlLabels: false
  themeCSS: "text, tspan, .label, .nodeLabel, .edgeLabel, .label span { font-family: Arial, sans-serif !important; }"
  themeVariables:
    fontFamily: "Arial, sans-serif"
    fontSize: "16px"
    primaryColor: "#EFF5FC"
    primaryTextColor: "#132B49"
    primaryBorderColor: "#4F6D91"
    lineColor: "#435D78"
    secondaryColor: "#E5F5F4"
    tertiaryColor: "#FFFFFF"
    edgeLabelBackground: "#FFFFFF"
  class:
    hideEmptyMembersBox: true
---
classDiagram
    %% Reports and issue types
    direction TB
    class Report {
        <<abstract>>
        #int id
        #String title
        #String description
        #double lat
        #double lng
        #String photoUrl
        #LocalDate createdAt
        #List~Report~ duplicates
        +getUrgencyScore() int*
        +getDescription() String*
        +changeStatus(status) void
        +getState() ReportState
        +setState(state) void
        +addDuplicate(report) void
        +unwrap() Report
    }
    class Resident
    class User {
        <<abstract>>
    }
    class District {
        -int id
        -String name
    }
    class IssueCategory {
        -int id
        -String name
        -int baseSeverity
        +getBaseSeverity() int
    }
    class ReportStatus {
        -int id
        -String name
    }
    class ReportState {
        <<interface>>
    }
    class PotholeReport {
        -double depthCm
        +getUrgencyScore() int
        +getDescription() String
    }
    class SidewalkReport {
        -double lengthMeters
        +getUrgencyScore() int
        +getDescription() String
    }
    class StreetlightReport {
        -String poleNumber
        +getUrgencyScore() int
        +getDescription() String
    }
    class AccessibilityReport {
        -String facilityName
        +getUrgencyScore() int
        +getDescription() String
    }
    PotholeReport --|> Report
    SidewalkReport --|> Report
    StreetlightReport --|> Report
    AccessibilityReport --|> Report
    Report "*" --> "1" Resident : reporter
    Resident --|> User
    Report "*" --> "1" District : district
    Report "*" --> "1" IssueCategory : category
    Report "*" --> "1" ReportStatus : status
    Report --> "1" ReportState : reportState
    %% Each report may reference other reports through its duplicates collection.
    style Report fill:#FFF2C8,stroke:#9E6A09,color:#14213E,stroke-width:2px
```

## 04 · Creating the right report type

ReportCreator.forType selects a creator. Its fields method defines allowed inputs and its create method builds the concrete report.

New reports are saved as rows. The controller reconstructs the domain object for scoring or a status change. For example, PotholeReportCreator reads estimated_depth_cm and passes the value to PotholeReport.

The same creator defines accepted input fields and decides which of them the concrete report object needs.

```mermaid
---
config:
  theme: base
  htmlLabels: false
  themeCSS: "text, tspan, .label, .nodeLabel, .edgeLabel, .label span { font-family: Arial, sans-serif !important; }"
  themeVariables:
    fontFamily: "Arial, sans-serif"
    fontSize: "16px"
    primaryColor: "#EFF5FC"
    primaryTextColor: "#132B49"
    primaryBorderColor: "#4F6D91"
    lineColor: "#435D78"
    secondaryColor: "#E5F5F4"
    tertiaryColor: "#FFFFFF"
    edgeLabelBackground: "#FFFFFF"
  class:
    hideEmptyMembersBox: true
---
classDiagram
    %% Creating the right report type
    direction TB
    class ReportController {
        -validate(request) void
        -buildReport(summary, fields, photo) Report
    }
    class Subtype {
        <<enumeration>>
        POTHOLE
        STREETLIGHT
        SIDEWALK
        ACCESSIBILITY
    }
    class ReportCreator {
        <<interface>>
        +forType(type) ReportCreator$
        +fields() Map
        +create(data, fields) Report
    }
    class Data {
        <<record>>
        +int id
        +String title
        +String description
        +double lat
        +double lng
        +String photoUrl
        +LocalDate createdAt
        +ReportStatus status
        +IssueCategory category
        +District district
        +Resident reporter
        +ReportState state
    }
    %% Data is the nested record Report.Data. Subtype belongs to ReportRepository.
    class PotholeReportCreator {
        +fields() Map
        +create(data, fields) Report
    }
    class SidewalkReportCreator {
        +fields() Map
        +create(data, fields) Report
    }
    class StreetlightReportCreator {
        +fields() Map
        +create(data, fields) Report
    }
    class AccessibilityReportCreator {
        +fields() Map
        +create(data, fields) Report
    }
    class Report {
        <<abstract>>
    }
    class PotholeReport
    class SidewalkReport
    class StreetlightReport
    class AccessibilityReport
    ReportController ..> ReportCreator : selects
    ReportController ..> Data : assembles
    ReportCreator ..> Subtype : selects by
    ReportCreator ..> Data : accepts
    ReportCreator <|.. PotholeReportCreator
    ReportCreator <|.. SidewalkReportCreator
    ReportCreator <|.. StreetlightReportCreator
    ReportCreator <|.. AccessibilityReportCreator
    PotholeReportCreator ..> PotholeReport : creates
    SidewalkReportCreator ..> SidewalkReport : creates
    StreetlightReportCreator ..> StreetlightReport : creates
    AccessibilityReportCreator ..> AccessibilityReport : creates
    PotholeReport --|> Report
    SidewalkReport --|> Report
    StreetlightReport --|> Report
    AccessibilityReport --|> Report
    style ReportCreator fill:#FFF2C8,stroke:#9E6A09,color:#14213E,stroke-width:2px
```

## 05 · Hazards and photo evidence

A ReportDecorator is a Report and wraps one Report. The controller can stack several decorators on the same issue.

Near school adds 20 points, near hospital adds 15 and an accessibility hazard adds 10. Photo evidence adds zero points and requires a photo. Its stored configuration contains the JPEG data URL or an existing photo link.

The stored Decorator record is the database representation. ReportDecorator is the wrapper used when the app reads a report.

```mermaid
---
config:
  theme: base
  htmlLabels: false
  themeCSS: "text, tspan, .label, .nodeLabel, .edgeLabel, .label span { font-family: Arial, sans-serif !important; }"
  themeVariables:
    fontFamily: "Arial, sans-serif"
    fontSize: "16px"
    primaryColor: "#EFF5FC"
    primaryTextColor: "#132B49"
    primaryBorderColor: "#4F6D91"
    lineColor: "#435D78"
    secondaryColor: "#E5F5F4"
    tertiaryColor: "#FFFFFF"
    edgeLabelBackground: "#FFFFFF"
  class:
    hideEmptyMembersBox: true
---
classDiagram
    %% Hazards and photo evidence
    direction TB
    class Report {
        <<abstract>>
        +getUrgencyScore() int*
        +getDescription() String*
        +getPhotoUrl() String
        +unwrap() Report
    }
    class ReportDecorator {
        <<abstract>>
        #Report report
        +ReportDecorator(report)
        +getUrgencyScore() int
        +getDescription() String
        +getPhotoUrl() String
        +unwrap() Report
    }
    class NearSchoolDecorator {
        +getUrgencyScore() int
        +getDescription() String
    }
    class NearHospitalDecorator {
        +getUrgencyScore() int
        +getDescription() String
    }
    class AccessibilityHazardDecorator {
        +getUrgencyScore() int
        +getDescription() String
    }
    class PhotoEvidenceDecorator {
        +PhotoEvidenceDecorator(report)
        +getUrgencyScore() int
        +getDescription() String
    }
    class ReportController {
        -validatePhoto(photo) void$
        -decorators(request) List~Decorator~$
        +get(id, strategy, session) ReportView
    }
    class Decorator {
        <<record>>
        +String type
        +String configuration
    }
    %% Decorator is a stored ReportRepository record. ReportDecorator is the domain wrapper.
    Report <|-- ReportDecorator
    ReportDecorator --> "1" Report : wraps
    ReportDecorator <|-- NearSchoolDecorator
    ReportDecorator <|-- NearHospitalDecorator
    ReportDecorator <|-- AccessibilityHazardDecorator
    ReportDecorator <|-- PhotoEvidenceDecorator
    ReportController ..> Decorator : encodes tags
    ReportController ..> ReportDecorator : applies wrappers
    style ReportDecorator fill:#FFF2C8,stroke:#9E6A09,color:#14213E,stroke-width:2px
    style Decorator fill:#FFF2C8,stroke:#9E6A09,color:#14213E,stroke-width:2px
```

## 06 · Calculating urgency

The detail endpoint selects one strategy. All three start with the score of the decorated report.

Safety first doubles the score. Accessibility adds 50 for an underlying AccessibilityReport. Report count adds 10 per confirmed duplicate. UrgencyEvaluator exists separately. The controller calls the strategies directly.

With base severity 3, a pothole near a school scores 3 + 20 + 20 = 43. Safety first returns 86.

```mermaid
---
config:
  theme: base
  htmlLabels: false
  themeCSS: "text, tspan, .label, .nodeLabel, .edgeLabel, .label span { font-family: Arial, sans-serif !important; }"
  themeVariables:
    fontFamily: "Arial, sans-serif"
    fontSize: "16px"
    primaryColor: "#EFF5FC"
    primaryTextColor: "#132B49"
    primaryBorderColor: "#4F6D91"
    lineColor: "#435D78"
    secondaryColor: "#E5F5F4"
    tertiaryColor: "#FFFFFF"
    edgeLabelBackground: "#FFFFFF"
  class:
    hideEmptyMembersBox: true
---
classDiagram
    %% Calculating urgency
    direction TB
    class ReportController {
        +get(id, strategy, session) ReportView
    }
    class Strategy {
        <<enumeration>>
        SAFETY_FIRST
        ACCESSIBILITY
        REPORT_COUNT
    }
    class UrgencyStrategy {
        <<interface>>
        +calculate(report) int
    }
    class SafetyFirstStrategy {
        +calculate(report) int
    }
    class AccessibilityStrategy {
        +calculate(report) int
    }
    class ReportCountStrategy {
        +calculate(report) int
        +calculate(report, duplicateCount) int
    }
    class Report {
        <<abstract>>
        +getUrgencyScore() int*
        +getDuplicates() List~Report~
        +unwrap() Report
    }
    class UrgencyEvaluator {
        -UrgencyStrategy strategy
        +setStrategy(strategy) void
        +evaluate(report) int
    }
    ReportController ..> Strategy : reads
    ReportController ..> SafetyFirstStrategy : default
    ReportController ..> AccessibilityStrategy
    ReportController ..> ReportCountStrategy : passes link count
    SafetyFirstStrategy ..|> UrgencyStrategy
    AccessibilityStrategy ..|> UrgencyStrategy
    ReportCountStrategy ..|> UrgencyStrategy
    UrgencyEvaluator --> UrgencyStrategy : strategy
    UrgencyStrategy ..> Report : scores
    style UrgencyStrategy fill:#FFF2C8,stroke:#9E6A09,color:#14213E,stroke-width:2px
    style Strategy fill:#FFF2C8,stroke:#9E6A09,color:#14213E,stroke-width:2px
```

## 07 · Allowed status changes

ReportState rejects unsupported actions by default. Each concrete state below lists its successful actions.

The first volunteer moves Pending to Assigned. Removing the last volunteer reverses it. Start moves Assigned to In Progress. Resolve and reopen move between In Progress and Resolved. Only Pending can be rejected. Rejected is final.

The controller updates the saved status only if the previous status still matches. This protects against concurrent changes.

```mermaid
---
config:
  theme: base
  htmlLabels: false
  themeCSS: "text, tspan, .label, .nodeLabel, .edgeLabel, .label span { font-family: Arial, sans-serif !important; }"
  themeVariables:
    fontFamily: "Arial, sans-serif"
    fontSize: "16px"
    primaryColor: "#EFF5FC"
    primaryTextColor: "#132B49"
    primaryBorderColor: "#4F6D91"
    lineColor: "#435D78"
    secondaryColor: "#E5F5F4"
    tertiaryColor: "#FFFFFF"
    edgeLabelBackground: "#FFFFFF"
  class:
    hideEmptyMembersBox: true
---
classDiagram
    %% Allowed status changes
    direction TB
    class ReportController {
        +changeTeam(id, action, request, session) AdminReport
        +changeStatus(id, action, session) Summary
        -transition(reports, row, action) Report
    }
    class Report {
        <<abstract>>
        #ReportState reportState
        #ReportStatus status
        +getState() ReportState
        +setState(state) void
        +changeStatus(status) void
    }
    class ReportState {
        <<interface>>
        +assign(report) void
        +unassign(report) void
        +startWork(report) void
        +resolve(report) void
        +reject(report) void
        +reopen(report) void
    }
    class PendingState {
        +assign(report) void
        +reject(report) void
    }
    class AssignedState {
        +unassign(report) void
        +startWork(report) void
    }
    class InProgressState {
        +resolve(report) void
    }
    class ResolvedState {
        +reopen(report) void
    }
    class RejectedState
    class ReportRepository {
        +updateStatus(id, expectedStatusId, newStatusId) boolean
        +updateVolunteerStatus(reportId, status) void
    }
    %% PendingState.resolve and reopen explicitly reject the action.
    ReportController ..> Report : changes status
    ReportController ..> ReportRepository : saves
    Report --> "1" ReportState : current state
    ReportState <|.. PendingState
    ReportState <|.. AssignedState
    ReportState <|.. InProgressState
    ReportState <|.. ResolvedState
    ReportState <|.. RejectedState
    style ReportState fill:#FFF2C8,stroke:#9E6A09,color:#14213E,stroke-width:2px
    style Report fill:#FFF2C8,stroke:#9E6A09,color:#14213E,stroke-width:2px
```

## 08 · Assigning individual volunteers

An admin supplies one volunteer ID per request. The repository checks registration and saves the assignment.

Teams can change only while a report is Pending or Assigned. Work requires a nonempty team. Admins see the full list of IDs. Each volunteer sees their assigned reports through assignedToMe.

Adding a second volunteer keeps the report Assigned. Removing that volunteer leaves the first one on the team.

```mermaid
---
config:
  theme: base
  htmlLabels: false
  themeCSS: "text, tspan, .label, .nodeLabel, .edgeLabel, .label span { font-family: Arial, sans-serif !important; }"
  themeVariables:
    fontFamily: "Arial, sans-serif"
    fontSize: "16px"
    primaryColor: "#EFF5FC"
    primaryTextColor: "#132B49"
    primaryBorderColor: "#4F6D91"
    lineColor: "#435D78"
    secondaryColor: "#E5F5F4"
    tertiaryColor: "#FFFFFF"
    edgeLabelBackground: "#FFFFFF"
  class:
    hideEmptyMembersBox: true
---
classDiagram
    %% Assigning individual volunteers
    direction TB
    class AssignRequest {
        <<record>>
        +int volunteerId
    }
    class ReportController {
        +changeTeam(id, action, request, session) AdminReport
        +assignedToMe(session) List~VolunteerReport~
        -team(reports, id) List~Integer~$
        -transition(reports, row, action) Report
    }
    class AuthController {
        +requireAdmin(session, users) User$
        +requireUser(session, users) User$
    }
    class UserRepository {
        +findById(id) Optional~User~
    }
    class ReportRepository {
        +assignedVolunteers(reportId) Map
        +assignVolunteer(reportId, volunteerId) boolean
        +unassignVolunteer(reportId, volunteerId) boolean
        +findByVolunteerId(volunteerId) List~ReportRow~
        +updateVolunteerStatus(reportId, status) void
    }
    class AdminReport {
        <<record>>
        +Summary report
        +List~Integer~ assignedVolunteerIds
        +List~DuplicateMatch~ possibleDuplicates
    }
    class VolunteerReport {
        <<record>>
        +int id
        +Subtype type
        +Details details
        +String status
    }
    class report_volunteers {
        <<table>>
        report_id
        volunteer_id
        assigned_at
        status
    }
    class volunteers {
        <<table>>
        user_id
    }
    class reports {
        <<table>>
        id
    }
    AssignRequest <.. ReportController : reads
    AuthController <.. ReportController : authorizes
    UserRepository <-- ReportController : looks up user
    ReportController ..> ReportRepository : changes team
    ReportController ..> AdminReport : returns team
    ReportController ..> VolunteerReport : lists assigned work
    ReportRepository ..> report_volunteers : reads and writes
    report_volunteers "0..*" -- "1" reports
    report_volunteers "0..*" -- "1" volunteers
    style ReportController fill:#FFF2C8,stroke:#9E6A09,color:#14213E,stroke-width:2px
    style AssignRequest fill:#FFF2C8,stroke:#9E6A09,color:#14213E,stroke-width:2px
```

## 09 · Status and assignment notifications

After a successful status change, the controller publishes an update to the resident who filed the report.

ReportSubscriber sends the new status through the shared NotificationSender. An assignment or removal also sends a direct message to the affected volunteer, even when the report status stays the same.

When work starts, the publisher calls update() on the subscriber. It reads the report title and new status, then contacts the resident.

```mermaid
---
config:
  theme: base
  htmlLabels: false
  themeCSS: "text, tspan, .label, .nodeLabel, .edgeLabel, .label span { font-family: Arial, sans-serif !important; }"
  themeVariables:
    fontFamily: "Arial, sans-serif"
    fontSize: "16px"
    primaryColor: "#EFF5FC"
    primaryTextColor: "#132B49"
    primaryBorderColor: "#4F6D91"
    lineColor: "#435D78"
    secondaryColor: "#E5F5F4"
    tertiaryColor: "#FFFFFF"
    edgeLabelBackground: "#FFFFFF"
  class:
    hideEmptyMembersBox: true
---
classDiagram
    %% Status and assignment notifications
    direction TB
    class ReportController {
        -NotificationSender notifications
        -notifyReporter(report) void
        +changeTeam(id, action, request, session) AdminReport
    }
    class Publisher {
        <<interface>>
        +subscribe(subscriber) void
        +unsubscribe(subscriber) void
        +notifySubscribers() void
    }
    class Subscriber {
        <<interface>>
        +update() void
    }
    class ReportPublisher {
        -List~Subscriber~ subscribers
        +subscribe(subscriber) void
        +unsubscribe(subscriber) void
        +notifySubscribers() void
    }
    class ReportSubscriber {
        -Resident resident
        -Report report
        -NotificationSender sender
        +update() void
    }
    class Report {
        <<abstract>>
        +getReporter() Resident
        +getStatus() ReportStatus
        +getTitle() String
    }
    class Resident
    class NotificationSender {
        +send(to, msg) boolean
    }
    class NotificationStrategy {
        <<interface>>
        +send(to, msg) DeliveryResult
    }
    Publisher <|.. ReportPublisher
    Subscriber <|.. ReportSubscriber
    ReportController ..> ReportPublisher : creates after commit
    ReportController ..> ReportSubscriber : subscribes
    ReportPublisher o-- "0..*" Subscriber : notifies
    ReportSubscriber --> Resident : recipient
    ReportSubscriber --> Report : reads status
    ReportSubscriber --> NotificationSender : messages resident
    ReportController --> NotificationSender : messages volunteer
    NotificationSender --> NotificationStrategy : selected channel
    style ReportPublisher fill:#FFF2C8,stroke:#9E6A09,color:#14213E,stroke-width:2px
    style ReportSubscriber fill:#FFF2C8,stroke:#9E6A09,color:#14213E,stroke-width:2px
```

## 10 · Finding and confirming duplicates

Only unlinked, open reports of the same type are compared. A suggestion becomes a saved link when an admin confirms it.

Two pins must be within 50 m. If a pin is missing, compare normalized addresses within the same district. If either address is also missing, potholes can match by road. Confirmation rechecks the suggestion. The UI uses the lower ID as the original.

A suggestion is visible to admins. It adds no urgency points until it is linked. Unlinking allows the pair to be suggested again.

```mermaid
---
config:
  theme: base
  htmlLabels: false
  themeCSS: "text, tspan, .label, .nodeLabel, .edgeLabel, .label span { font-family: Arial, sans-serif !important; }"
  themeVariables:
    fontFamily: "Arial, sans-serif"
    fontSize: "16px"
    primaryColor: "#EFF5FC"
    primaryTextColor: "#132B49"
    primaryBorderColor: "#4F6D91"
    lineColor: "#435D78"
    secondaryColor: "#E5F5F4"
    tertiaryColor: "#FFFFFF"
    edgeLabelBackground: "#FFFFFF"
  class:
    hideEmptyMembersBox: true
---
classDiagram
    %% Finding and confirming duplicates
    direction TB
    class ReportController {
        -int DUPLICATE_RADIUS_METERS$
        -matchesFor(reports, id) List~DuplicateMatch~$
        +linkDuplicate(id, request, session) void
        +unlinkDuplicate(id, duplicateId, session) void
    }
    class DuplicateRequest {
        <<record>>
        +int duplicateId
        +Boolean confirmMatch
    }
    class ReportRepository {
        +possibleDuplicates(reportId, radiusMeters) Map
        -distanceMeters(lat1, lon1, lat2, lon2) double$
        +addDuplicate(originalId, duplicateId) boolean
        +removeDuplicate(originalId, duplicateId) boolean
        +getDuplicates(originalId) List~ReportRow~
        +originalIds(duplicateId) List~Integer~
    }
    class DuplicateMatch {
        <<record>>
        +int id
        +String reason
        +Integer distanceMeters
    }
    class AdminReport {
        <<record>>
        +List~DuplicateMatch~ possibleDuplicates
    }
    class ReportView {
        <<record>>
        +List~Integer~ duplicateIds
        +List~Integer~ originalIds
        +List~DuplicateMatch~ possibleDuplicates
    }
    class report_duplicates {
        <<table>>
        report_id
        duplicate_report_id
    }
    class ReportCountStrategy {
        +calculate(report, duplicateCount) int
    }
    DuplicateRequest <.. ReportController : reads
    ReportController ..> ReportRepository : checks and links
    ReportController ..> ReportCountStrategy : confirmed count only
    ReportRepository ..> report_duplicates : persists links
    ReportRepository ..> DuplicateMatch : suggests
    AdminReport --> "0..*" DuplicateMatch
    ReportView --> "0..*" DuplicateMatch
    style DuplicateMatch fill:#FFF2C8,stroke:#9E6A09,color:#14213E,stroke-width:2px
    style DuplicateRequest fill:#FFF2C8,stroke:#9E6A09,color:#14213E,stroke-width:2px
```

## 11 · Finding an address with Photon

The controller calls LocationSearch. The proxy and the Photon client implement the same search method, so the proxy can answer a request itself.

The key combines normalized text and map center. On a miss, the proxy calls Photon and caches a successful list for 10 minutes. Each backend keeps up to 100 entries and evicts the least recently used. A failed request can be retried immediately.

Searching for City Stars and then city stars at the same map center reuses the result. A different center gets its own cache entry.

```mermaid
---
config:
  theme: base
  htmlLabels: false
  themeCSS: "text, tspan, .label, .nodeLabel, .edgeLabel, .label span { font-family: Arial, sans-serif !important; }"
  themeVariables:
    fontFamily: "Arial, sans-serif"
    fontSize: "16px"
    primaryColor: "#EFF5FC"
    primaryTextColor: "#132B49"
    primaryBorderColor: "#4F6D91"
    lineColor: "#435D78"
    secondaryColor: "#E5F5F4"
    tertiaryColor: "#FFFFFF"
    edgeLabelBackground: "#FFFFFF"
  class:
    hideEmptyMembersBox: true
---
classDiagram
    %% Finding an address with Photon
    direction TB
    class ReportController {
        -LocationSearch locationSearch
        +locations(q, lat, lon, session) List~Place~
    }
    class LocationSearch {
        <<interface>>
        +search(query, centerLat, centerLon) List~Place~
    }
    class LocationSearchProxy {
        -LocationSearch realSearch
        -Clock clock
        -LinkedHashMap cache
        -int MAX_SEARCHES$
        -Duration LIFETIME$
        +search(query, centerLat, centerLon) List~Place~
    }
    class PhotonLocationSearch {
        -HttpClient client
        -String endpoint
        +search(query, centerLat, centerLon) List~Place~
        -places(features) List~Place~$
    }
    class Key {
        <<record>>
        +String query
        +double centerLat
        +double centerLon
    }
    class Entry {
        ~List~Place~ places
        ~Instant expiresAt
    }
    class Place {
        <<record>>
        +String address
        +double latitude
        +double longitude
    }
    class HttpClient {
        <<JDK>>
        +send(request, handler) HttpResponse
    }
    %% The production delegate is PhotonLocationSearch. Key and Entry belong to LocationSearchProxy.
    ReportController --> LocationSearch : calls
    LocationSearch <|.. LocationSearchProxy
    LocationSearch <|.. PhotonLocationSearch
    LocationSearchProxy --> "1" LocationSearch : realSearch
    LocationSearchProxy *-- Key : indexes by
    LocationSearchProxy *-- Entry : caches up to 100
    Entry --> Place : up to 5 results
    PhotonLocationSearch ..> Place : maps GeoJSON
    PhotonLocationSearch --> HttpClient : calls Photon
    style LocationSearchProxy fill:#FFF2C8,stroke:#9E6A09,color:#14213E,stroke-width:2px
    style LocationSearch fill:#FFF2C8,stroke:#9E6A09,color:#14213E,stroke-width:2px
```

## 12 · Resident, admin and volunteer dashboards

The resident and admin panels reuse Reports. Admins get extra controls for changing status, reviewing duplicates and editing the team.

ReportTeam also appears in VolunteerAdmin. The Volunteer page lists assigned work. App handles the Theme toggle and stores the preference in localStorage. The first visit uses the device preference.

The same ReportDialog opens a new report, edits a pending one or displays existing details. Its admin controls depend on the role.

```mermaid
---
config:
  theme: base
  htmlLabels: false
  themeCSS: "text, tspan, .label, .nodeLabel, .edgeLabel, .label span { font-family: Arial, sans-serif !important; }"
  themeVariables:
    fontFamily: "Arial, sans-serif"
    fontSize: "16px"
    primaryColor: "#EFF5FC"
    primaryTextColor: "#132B49"
    primaryBorderColor: "#4F6D91"
    lineColor: "#435D78"
    secondaryColor: "#E5F5F4"
    tertiaryColor: "#FFFFFF"
    edgeLabelBackground: "#FFFFFF"
  class:
    hideEmptyMembersBox: true
---
classDiagram
    %% Resident, admin and volunteer dashboards
    direction TB
    %% React functions and modules. Arrows indicate rendering or a call, not Java inheritance.
    class App {
        <<React>>
        dark
        toggleTheme()
    }
    class UserPanel
    class AdminPanel
    class Volunteer
    class VolunteerAdmin
    class ReportAssignments
    class Reports {
        <<React>>
        admin
        rows
        load()
        open(id)
    }
    class ReportDialog {
        <<React>>
        save(body)
        remove()
        changeStatus(action)
        changeDuplicate(originalId, duplicateId, action)
    }
    class ReportForm
    class Status
    class ReportDetails
    class ReportTeam {
        <<React>>
        change(id, adding)
    }
    class DuplicateLinks
    class ConfirmedDuplicates
    class api {
        <<module>>
        myReports()
        adminReports()
        reportOptions()
        report(id)
        changeReportStatus(id, action)
        linkDuplicate(id, duplicateId, confirmMatch)
        unlinkDuplicate(id, duplicateId)
        myAssignedReports()
        assignReport(id, volunteerId)
        unassignReport(id, volunteerId)
    }
    class localStorage {
        <<browser>>
    }
    App --> UserPanel
    App --> AdminPanel
    App --> Volunteer
    App ..> localStorage : saves theme
    UserPanel --> Reports : resident
    AdminPanel --> Reports : admin
    AdminPanel --> VolunteerAdmin
    VolunteerAdmin --> ReportAssignments
    ReportAssignments --> ReportTeam
    Reports --> Status
    Reports --> ReportDialog
    ReportDialog --> ReportForm
    ReportDialog --> ReportDetails
    ReportDialog --> DuplicateLinks
    DuplicateLinks --> ConfirmedDuplicates
    ReportDialog --> ReportTeam
    Reports ..> api : loads lists
    ReportAssignments ..> api
    ReportDialog ..> api : updates
    ReportTeam ..> api : edits team
    Volunteer ..> api : loads assignments
    style Reports fill:#FFF2C8,stroke:#9E6A09,color:#14213E,stroke-width:2px
    style ReportDialog fill:#FFF2C8,stroke:#9E6A09,color:#14213E,stroke-width:2px
    style ReportTeam fill:#FFF2C8,stroke:#9E6A09,color:#14213E,stroke-width:2px
```

## 13 · Submitting a report with a photo and pin

Residents can choose a search result, click the map or enter coordinates. The form submits the chosen point and optional photo together.

Address searches go to the resident-only Java endpoint. Leaflet loads map tiles separately. The browser accepts JPEG, PNG and WebP up to 10 MB, then creates a JPEG up to 1280 pixels on its longest side and 1 MB.

Choosing an address moves the pin. A later map click updates the coordinates. The resident can still enter the coordinates by hand if search fails.

```mermaid
---
config:
  theme: base
  htmlLabels: false
  themeCSS: "text, tspan, .label, .nodeLabel, .edgeLabel, .label span { font-family: Arial, sans-serif !important; }"
  themeVariables:
    fontFamily: "Arial, sans-serif"
    fontSize: "16px"
    primaryColor: "#EFF5FC"
    primaryTextColor: "#132B49"
    primaryBorderColor: "#4F6D91"
    lineColor: "#435D78"
    secondaryColor: "#E5F5F4"
    tertiaryColor: "#FFFFFF"
    edgeLabelBackground: "#FFFFFF"
  class:
    hideEmptyMembersBox: true
---
classDiagram
    %% Submitting a report with a photo and pin
    direction TB
    class ReportDialog {
        <<React>>
        save(body)
    }
    class ReportForm {
        <<React>>
        districtId
        photo
        choosePhoto(event)
        submit(event)
    }
    class ReportLocation {
        <<React>>
        point
        choosePlace(place)
    }
    class ReportPhoto {
        <<React>>
        photo
    }
    class preparePhoto {
        <<function>>
        preparePhoto(file)
    }
    class AddressSearch {
        <<React>>
        address
        places
        search()
        choose(place)
    }
    class ReportMap {
        <<React>>
        district
        point
        onPick
    }
    class places {
        <<module>>
        districtCenter(district)
        searchPlaces(query, district, signal)
    }
    class Leaflet {
        <<library>>
        map(container, options)
        tileLayer(url, options)
    }
    class api {
        <<module>>
        createReport(body)
        updateReport(id, body)
    }
    class ReportController {
        <<Java>>
        +locations(q, lat, lon, session) List~Place~
        +create(request, session) Summary
        +update(id, request, session) Summary
    }
    ReportDialog --> ReportForm : passes onSave
    ReportDialog ..> api : saves
    ReportForm --> ReportLocation
    ReportForm ..> preparePhoto : resizes upload
    ReportForm --> ReportPhoto : preview
    ReportLocation --> AddressSearch : passes onSelect
    ReportLocation --> ReportMap : passes onPick
    AddressSearch ..> places : searches
    ReportMap ..> places : centers
    ReportMap ..> Leaflet : OpenStreetMap tiles
    places ..> ReportController : GET locations
    api ..> ReportController : POST or PUT
    style ReportForm fill:#FFF2C8,stroke:#9E6A09,color:#14213E,stroke-width:2px
    style ReportLocation fill:#FFF2C8,stroke:#9E6A09,color:#14213E,stroke-width:2px
```

## 14 · How the module is tested

The Java tests cover the controller, database operations and address search. Two Node tests check the frontend search helper.

Controller and repository tests use temporary PostgreSQL databases. Proxy tests control time and count calls. A local HTTP server tests Photon responses, including Arabic text, without contacting the public provider.

Run the Java tests with ./mvnw test. From the project root, run node --test frontend/test/places.test.js for the browser helper.

```mermaid
---
config:
  theme: base
  htmlLabels: false
  themeCSS: "text, tspan, .label, .nodeLabel, .edgeLabel, .label span { font-family: Arial, sans-serif !important; }"
  themeVariables:
    fontFamily: "Arial, sans-serif"
    fontSize: "16px"
    primaryColor: "#EFF5FC"
    primaryTextColor: "#132B49"
    primaryBorderColor: "#4F6D91"
    lineColor: "#435D78"
    secondaryColor: "#E5F5F4"
    tertiaryColor: "#FFFFFF"
    edgeLabelBackground: "#FFFFFF"
  class:
    hideEmptyMembersBox: true
---
classDiagram
    %% How the module is tested
    direction LR
    class ReportControllerTest {
        <<JUnit>>
        ~startDatabase() void$
        ~setup() void
        -call(request, user, expected) JsonNode
    }
    class ReportRepositoryTest {
        <<JUnit>>
        ~startPostgres() void$
        ~prepareDatabase() void
    }
    class LocationSearchProxyTest {
        <<JUnit>>
    }
    class PhotonLocationSearchTest {
        <<JUnit>>
    }
    class PlacesTest["places.test.js"] {
        <<Node>>
    }
    class ReportController
    class ReportRepository
    class LocationSearchProxy
    class PhotonLocationSearch
    class EmbeddedPostgres
    class MockMvc
    class HttpServer
    class places {
        <<module>>
        searchPlaces(query, district, signal)
    }
    class LocationSearch {
        <<interface>>
    }
    ReportControllerTest ..> MockMvc : performs requests
    MockMvc ..> ReportController : dispatches
    ReportControllerTest ..> EmbeddedPostgres
    ReportRepositoryTest ..> EmbeddedPostgres
    ReportRepositoryTest ..> ReportRepository
    ReportControllerTest ..> LocationSearch : mocks
    LocationSearchProxyTest ..> LocationSearchProxy
    PhotonLocationSearchTest ..> LocationSearchProxy
    PhotonLocationSearchTest ..> HttpServer : simulates Photon
    PhotonLocationSearchTest ..> PhotonLocationSearch
    PlacesTest ..> places : mocks fetch
    style ReportControllerTest fill:#FFF2C8,stroke:#9E6A09,color:#14213E,stroke-width:2px
    style LocationSearchProxyTest fill:#FFF2C8,stroke:#9E6A09,color:#14213E,stroke-width:2px
```
