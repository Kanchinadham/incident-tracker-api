# Incident Tracker API

A dependency-free Java REST API for recording and tracking operational incidents. It models a practical incident-management workflow, from opening a ticket to investigation and resolution.

## Technology
Java 17+, JDK HTTP Server, concurrent in-memory storage, JSON responses.

## Run locally

```sh
java IncidentServer.java 127.0.0.1 8080
```

## API
| Method | Endpoint | Description |
| --- | --- | --- |
| GET | /health | Health check |
| GET | /incidents | List incidents |
| POST | /incidents | Create incident |
| GET | /incidents/{id} | Retrieve by ID |
| PATCH | /incidents/{id} | Update status |

Write requests use URL-encoded form data and responses use JSON. Valid severities: LOW, MEDIUM, HIGH, CRITICAL. Valid statuses: OPEN, INVESTIGATING, RESOLVED.

## Try it

```sh
curl http://127.0.0.1:8080/health
curl -X POST http://127.0.0.1:8080/incidents -d 'title=API+latency&severity=HIGH'
curl http://127.0.0.1:8080/incidents
curl -X PATCH http://127.0.0.1:8080/incidents/1 -d 'status=INVESTIGATING'
curl -X PATCH http://127.0.0.1:8080/incidents/1 -d 'status=RESOLVED'
```

## Architecture

HTTP request → route + validation → thread-safe incident store → JSON response.

Verified locally: health, create, read, list, update, invalid input and missing incident.

## Scope

Working portfolio prototype. Data is in memory and resets when restarted. It binds to localhost by default. Production enhancements would include database persistence, authentication, TLS, pagination and audit history.
