# Technischer Überblick

## Motivation

Das Projekt untersucht ein leichtgewichtiges Backend zum Austausch temporärer
Dateien zwischen Nutzern oder automatisierten Systemen. Uploads besitzen
explizite Lebensdauern und optionale Abruflimits. Relevante Ereignisse werden
protokolliert; ein geplanter Cleanup entfernt abgelaufene Zustände.

## Zentrale Abläufe

### Session-Erstellung

Ein Client registriert einen Nutzer und erzeugt eine temporäre Session. ID und
Token autorisieren nachfolgende Operationen.

### Upload und Download

Vor der Persistenz prüft die API Metadaten, Lebensdauer und Session-Kontext. Ein
Download kontrolliert Ablauf und View-Limit, erfasst den Zugriff und entfernt
Inhalte, sobald deren Lifecycle-Regeln dies verlangen.

### Inbox und Cleanup

Aktive Uploads lassen sich mit Paging und Filtern abfragen. Geplante Use Cases
entfernen abgelaufene Sessions, Uploads und Logs gemäß Konfiguration.

## Architekturentscheidungen

- Domain-IDs sind eigene Value Objects.
- Inbound Use Cases werden über Application Ports angeboten.
- REST-Ressourcen übersetzen HTTP-Requests in diese Use Cases.
- Persistence Ports entkoppeln Anwendungskern und JPA.
- API-DTOs und Datenbank-Entities besitzen getrennte Mapper.
- Result Types vereinheitlichen Erfolg und Fehlerbehandlung.

## Testansatz

Unit-Tests prüfen Anwendungsfälle; Persistenztests prüfen Mapping und Lifecycle.
REST-Integrationstests decken Nutzer-, Session-, Inbox- und File-Flows ab.
Scheduler-Verhalten wird über deterministisch aufgerufene Use Cases validiert.

## Anforderungen an einen Produktivbetrieb

Erforderlich wären insbesondere dauerhafter Object Storage, eine produktive
Datenbank, Transportverschlüsselung, Upload-Scanning, Quotas, Rate Limiting,
Observability und ein dokumentiertes Autorisierungsmodell.
