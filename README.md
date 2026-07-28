# File-Sharing Backend

## Überblick

Dieses Quarkus-REST-Backend modelliert eine temporäre File-Sharing-Plattform.
Uploads werden in Sessions gruppiert, mit Lebensdauer und Abruflimits versehen
und durch einen geplanten Cleanup bereinigt. Das Hochschulprojekt fokussiert
HTTP-Semantik, hexagonale Architektur, Persistenz und automatisierte Tests.

## Funktionsumfang

- Registrierung logischer Nutzer;
- Session-Authentifizierung mit zufälligen Tokens;
- Multipart-Upload, Metadatenabruf und Download;
- Inbox mit Paging und Filtern;
- partielle Aktualisierung und explizites Löschen;
- View-Limits und Ablaufzeiten;
- Hypermedia-Navigation über Links;
- strukturierte Fehlerantworten und periodischer Cleanup.

## Architektur

```mermaid
flowchart LR
    Client --> REST[REST-Ressourcen]
    Scheduler[Cleanup Scheduler] --> Inbound[Inbound Ports]
    REST --> Inbound
    Inbound --> Service[Application Service]
    Service --> Domain[Domainmodell]
    Service --> Outbound[Outbound Ports]
    Outbound --> Adapter[JPA-Persistenzadapter]
    Adapter --> H2[(H2)]
```

Der Anwendungskern hängt von Ports statt von Quarkus-Ressourcen oder
JPA-Entities ab. REST- und Persistenzadapter übernehmen Mapping und technische
Integration.

## REST API und HTTP-Semantik

| Ressource | Zweck |
|---|---|
| `/users` | Registrierung |
| `/sessions` | Sharing-Sessions erzeugen und abfragen |
| `/files` | Dateien hochladen |
| `/files/{id}` | Metadaten lesen, ändern oder löschen |
| `/files/{id}/download` | Inhalt abrufen und Zugriff erfassen |
| `/inbox` | aktive Uploads filtern und seitenweise lesen |

Statuscodes, `Location`-Header, Link-DTOs und strukturierte Errors bilden den
Workflow ab. Die API ist eine Lehrschnittstelle ohne garantierte
Produktionsstabilität.

## Datenmodell und Persistenz

Das Domainmodell umfasst `User`, `Session`, `Upload`, `View` und `LogEntry`
sowie typisierte IDs und Session Tokens. Separate JPA-Entities und ein
Persistence Mapper verhindern, dass Datenbankdetails direkt in den
Anwendungskern gelangen. Für das Lab wird eine In-Memory-H2-Datenbank genutzt.

## Validierung und Fehlerbehandlung

REST-Eingaben werden validiert und auf Domain-Operationen abgebildet.
Fehlerergebnisse werden zentral in nachvollziehbare HTTP-Antworten übersetzt.
Lebensdauer, Dateimetadaten, Paging-Parameter und Zustandsübergänge werden
explizit geprüft.

## Lokale Ausführung

Voraussetzungen: JDK 21 und Maven beziehungsweise der Maven Wrapper.

```bash
./mvnw quarkus:dev
./mvnw clean package
java -jar target/quarkus-app/quarkus-run.jar
```

## Tests

```bash
./mvnw clean verify
```

Der erneut verifizierte Stand umfasst **99 erfolgreiche Unit-Tests** und
**12 erfolgreiche Integrationstests**. Abgedeckt sind Anwendungsvorgänge,
REST-Flows, Persistenz-Mapping, Cleanup und Fehlerbehandlung.

## Mein Beitrag

Das Repository dokumentiert ein Teamprojekt. Meine sichtbaren Beiträge
umfassen insbesondere Arbeiten an Anwendung und Persistenz,
Integrationskorrekturen, automatisierte Tests und technische Dokumentation.
Die Darstellung beansprucht keine alleinige Entwicklung des Gesamtsystems.

## Technische Dokumentation

Eine bereinigte technische Zusammenfassung steht unter
[`docs/technical-overview.md`](docs/technical-overview.md). Das ursprüngliche
LaTeX-Paper und Abgabeunterlagen sind nicht Bestandteil des öffentlichen
Exports.

## Bekannte Grenzen

- H2 läuft im Speicher und ist nicht dauerhaft.
- Dateiinhalt wird über ein Lehr-Persistenzmodell gespeichert und ist nicht für
  große Objekte ausgelegt.
- Malware-Scanning und Content-Type-Verifikation fehlen.
- Rate Limiting, verteilte Locks und Multi-Instance-Cleanup sind nicht umgesetzt.
- TLS und produktive Autorisierung müssen an einer Deployment-Grenze ergänzt werden.

## Hochschulprojekt

Das Backend entstand als akademisches Teamprojekt an der THWS. Der Export
enthält weder Aufgabenstellung, Abgabe-PDFs, Feedback, Matrikelnummern,
Präsentationsvideo noch Kursmaterial. Eine Lizenz wird ohne geklärte
Berechtigung nicht hinzugefügt.
