# Market Terminal

An independent, terminal-inspired equities dashboard built with Java 21,
Quarkus, Lombok and DTOs. It uses an existing OpenBB Platform API for symbol
search, quotes, six-month closing-price charts, company profiles, annual
income statements and news. Watchlists are stored locally in the browser.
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
| `OPENBB_DATA_PROVIDER` | `nasdaq` | OpenBB's upstream data provider; it must support the requested endpoints. |
| `QUARKUS_HTTP_PORT` | `8080` | Terminal HTTP port. |

Add optional data-provider keys to the **OpenBB** container, not this
application; see that repository's `.env.example`. The terminal does not
configure credentials in an already running OpenBB process.

The terminal and OpenBB API have no authentication. Do not expose either
service publicly without independently configuring access controls. Values are
shown as provided, and financial statement units may vary by provider.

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
