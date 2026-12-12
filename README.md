# Market Terminal

An independent, terminal-inspired market dashboard built with Java 21,
Quarkus, Lombok and DTOs. The equity workspace provides search, quotes, price
history, profiles, fundamentals and news. The Data Explorer discovers the live
OpenAPI schemas of the configured OpenBB Platform and Brazilian data API, then
lets users invoke documented GET and POST operations without hardcoding each
endpoint. Watchlists are stored locally in the browser.
This project is not affiliated with Bloomberg or OpenBB.

## Requirements

- Docker and an existing OpenBB Platform API. The tested image is
  [`ghcr.io/felipeschreiber/openbb-platform`](https://github.com/FelipeSchreiber/openbb-docker).
- The default data source is the OpenBB Nasdaq provider. It does not need an
  API key, but availability, coverage, rate limits and data delay depend on
  the provider. This terminal does not provide trading or real-time guarantees.

## Run on Linux

First start OpenBB as described in the linked repository, bound to
`127.0.0.1:6900`. Then, in this repository:

```bash
cp .env.example .env
docker build -t market-terminal .
docker run --rm --name market-terminal --network host \
  --env-file .env -e QUARKUS_HTTP_HOST=127.0.0.1 market-terminal
```

Open [http://127.0.0.1:8080](http://127.0.0.1:8080). Host networking is
needed here because the existing backend is bound to the host's loopback
interface. The terminal is also bound to loopback. Stop it with `Ctrl+C`.

On Docker Desktop, use `OPENBB_BASE_URL=http://host.docker.internal:6900` in
`.env` and run the terminal with `-p 127.0.0.1:8080:8080` instead of
`--network host`; omit the `QUARKUS_HTTP_HOST` override. Docker Desktop's host
networking and access to host services depend on its configuration.

## Configuration

| Variable | Default | Description |
| --- | --- | --- |
| `MARKET_PROVIDER` | `openbb` | Application provider implementation. |
| `OPENBB_BASE_URL` | `http://127.0.0.1:6900` | OpenBB API origin reachable from the terminal container. |
| `OPENBB_DATA_PROVIDER` | `nasdaq` | OpenBB's upstream data provider for the equity dashboard. |
| `BRAZIL_API_URL` | `http://127.0.0.1:6901` | Brazilian companion API origin. |
| `QUARKUS_HTTP_PORT` | `8080` | Terminal HTTP port. |

Add optional data-provider keys to the **OpenBB** container, not this
application; see that repository's `.env.example`. The terminal does not
configure credentials in an already running OpenBB process.

The Data Explorer fetches `/openapi.json` from both configured services and
exposes only documented GET/POST operations. It loads the catalog in the browser
rather than adding the entire endpoint catalogue to an LLM prompt, avoiding the
context-budget failure shown in the earlier agent screenshot. Path and query
parameters are generated from OpenAPI; POST bodies can be supplied as JSON.

Start the Brazilian companion API using the instructions in
[openbb-docker](https://github.com/FelipeSchreiber/openbb-docker). On Linux host
networking, the default `127.0.0.1:6901` works when the companion API publishes
that port on the host. On Docker Desktop, set `BRAZIL_API_URL` to
`http://host.docker.internal:6901`.

The terminal and upstream APIs have no authentication by default. Do not expose
them publicly without independently configuring access controls. Provider
coverage, credentials, rate limits and data licensing remain upstream concerns.

## Terminal command line and security master

The command line accepts a deliberately small, explicit command grammar:

| Command | Function |
| --- | --- |
| `HELP` | List supported commands |
| `DES PETR4` | Security description and quote |
| `GP AAPL` | Price history |
| `FA MSFT` | Income statement |
| `NEWS PETR4` | Company news |

Commands are parsed against a strict allow-list; no shell, SQL, expression or
arbitrary URL execution is possible. The first security-master snapshot includes
a small, versioned seed of Brazilian and US equities, one Brazilian ETF and one
B3 interest-rate future. It exposes stable internal IDs, asset class, venue,
currency, country, instrument type and external identifiers through
`GET /api/securities` and `GET /api/securities/{symbol}`.

This is a reference-data bootstrap, not an institutional-grade golden copy.
Before production use, replace the seed with licensed/governed security master
feeds, add effective-dated identifier mappings, corporate actions, symbology
history, issuer/entity relationships, calendars, trading status and persistent
audit history. A B3 ticker is not assumed to be interchangeable with a US
provider ticker; source-specific symbol mappings must be configured explicitly.

## Provider architecture

`MarketDataProvider` defines the application contract using provider-neutral
DTOs. `OpenBbMarketDataProvider` adapts OpenBB responses, and
`MarketDataProviderFactory` selects the implementation from `MARKET_PROVIDER`.
To add a provider, implement the interface and register it in the factory;
the REST endpoints and UI can stay unchanged.

## Development

Use Java 21 and Maven 3.9:

```bash
mvn test
mvn quarkus:dev
```

`mvn package` produces a Quarkus fast-jar in `target/quarkus-app/`. The Docker
build runs the tests as part of packaging. API and UI errors are shown rather
than substituted with fabricated data.
