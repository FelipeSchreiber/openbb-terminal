"use strict";

const $ = id => document.getElementById(id);
let currentSymbol = "AAPL";
let requestVersion = 0;
let watchlist = [];

function message(element, text, isError = false) {
  element.textContent = text;
  element.classList.toggle("error", isError);
}

function loadWatchlist() {
  try {
    const stored = JSON.parse(localStorage.getItem("market-terminal-watchlist") || "[]");
    if (!Array.isArray(stored) || stored.some(symbol => typeof symbol !== "string" || !validSymbol(symbol))) {
      throw new Error("Invalid watchlist data");
    }
    watchlist = [...new Set(stored)];
  } catch (error) {
    message($("notice"), `Could not load watchlist: ${error.message}`, true);
  }
}

function validSymbol(symbol) {
  return /^[A-Z0-9][A-Z0-9.\-^=]{0,19}$/.test(symbol);
}

function renderWatchlist() {
  const container = $("watchlist");
  container.replaceChildren();
  for (const symbol of watchlist) {
    const row = document.createElement("div");
    row.className = "watch-item";
    const select = document.createElement("button");
    select.type = "button";
    select.textContent = symbol;
    select.addEventListener("click", () => loadSymbol(symbol));
    const remove = document.createElement("button");
    remove.type = "button";
    remove.textContent = "×";
    remove.setAttribute("aria-label", `Remove ${symbol} from watchlist`);
    remove.addEventListener("click", () => updateWatchlist(symbol, false));
    row.append(select, remove);
    container.append(row);
  }
  $("watch-button").textContent = watchlist.includes(currentSymbol) ? "− WATCHLIST" : "+ WATCHLIST";
}

function updateWatchlist(symbol, add) {
  const next = add ? [...new Set([...watchlist, symbol])] : watchlist.filter(item => item !== symbol);
  try {
    localStorage.setItem("market-terminal-watchlist", JSON.stringify(next));
    watchlist = next;
    renderWatchlist();
  } catch (error) {
    message($("notice"), `Could not save watchlist: ${error.message}`, true);
  }
}

async function get(path) {
  const response = await fetch(path, {headers: {"Accept": "application/json"}});
  if (!response.ok) {
    const contentType = response.headers.get("content-type") || "";
    const detail = contentType.includes("application/json") ? await response.json() : null;
    throw new Error(detail?.message || `Request failed (HTTP ${response.status})`);
  }
  return response.json();
}

function formatNumber(value, digits = 2) {
  return typeof value === "number" && Number.isFinite(value)
    ? new Intl.NumberFormat(undefined, {maximumFractionDigits: digits}).format(value)
    : "—";
}

function setQuote(quote) {
  $("company").textContent = quote.name || currentSymbol;
  $("price").textContent = formatNumber(quote.lastPrice);
  $("previous").textContent = formatNumber(quote.previousClose);
  $("volume").textContent = formatNumber(quote.volume, 0);
  $("market-cap").textContent = formatNumber(quote.marketCap, 0);
  const change = $("change");
  const percent = typeof quote.changePercent === "number" ? `${formatNumber(quote.changePercent * 100)}%` : "—";
  change.textContent = `${formatNumber(quote.change)} (${percent})`;
  change.className = `quote-value ${quote.change > 0 ? "positive" : quote.change < 0 ? "negative" : ""}`;
  $("quote-meta").textContent = [quote.marketStatus, quote.timestamp].filter(Boolean).join(" · ");
}

function setChart(points) {
  const chart = $("chart");
  const valid = points.filter(point => point.date && typeof point.close === "number" && Number.isFinite(point.close))
    .sort((a, b) => a.date.localeCompare(b.date));
  chart.replaceChildren();
  if (valid.length < 2) {
    chart.style.display = "none";
    message($("chart-message"), "Not enough price history.");
    return;
  }
  const values = valid.map(point => point.close);
  const min = Math.min(...values), max = Math.max(...values), range = max - min || 1;
  const line = document.createElementNS("http://www.w3.org/2000/svg", "polyline");
  line.setAttribute("points", valid.map((point, index) =>
    `${index * 800 / (valid.length - 1)},${220 - (point.close - min) / range * 200}`).join(" "));
  line.setAttribute("fill", "none");
  line.setAttribute("stroke", "#f6aa47");
  line.setAttribute("stroke-width", "2");
  line.setAttribute("vector-effect", "non-scaling-stroke");
  chart.append(line);
  chart.style.display = "block";
  message($("chart-message"), `High ${formatNumber(max)} · Low ${formatNumber(min)}`);
  $("chart-start").textContent = valid[0].date;
  $("chart-end").textContent = valid[valid.length - 1].date;
}

function setProfile(profile) {
  $("description").textContent = profile.description || "No description available.";
  $("sector").textContent = profile.sector || "—";
  $("industry").textContent = profile.industry || "—";
  $("exchange").textContent = profile.exchange || "—";
}

function setIncome(items) {
  const container = $("fundamentals");
  container.replaceChildren();
  if (!items.length) {
    message(container, "No income data available.");
    return;
  }
  const income = items[0];
  for (const [label, value] of [
    ["PERIOD ENDING", income.periodEnding || "—"],
    ["REVENUE", formatNumber(income.revenue)],
    ["GROSS PROFIT", formatNumber(income.grossProfit)],
    ["OPERATING INCOME", formatNumber(income.operatingIncome)],
    ["NET INCOME", formatNumber(income.netIncome)]
  ]) {
    const row = document.createElement("div");
    row.className = "row";
    const name = document.createElement("span");
    const data = document.createElement("span");
    name.textContent = label;
    data.textContent = value;
    row.append(name, data);
    container.append(row);
  }
}

function setNews(items) {
  const container = $("news");
  container.replaceChildren();
  if (!items.length) {
    message(container, "No news available.");
    return;
  }
  for (const item of items) {
    const row = document.createElement("div");
    row.className = "news-item";
    let url;
    try {
      url = new URL(item.url);
    } catch {
      url = null;
    }
    const title = document.createElement(url && ["http:", "https:"].includes(url.protocol) ? "a" : "span");
    title.textContent = item.title || "Untitled";
    if (title instanceof HTMLAnchorElement) {
      title.href = url.href;
      title.target = "_blank";
      title.rel = "noopener noreferrer";
    }
    const meta = document.createElement("div");
    meta.className = "hint";
    meta.textContent = [item.publisher, item.date].filter(Boolean).join(" · ");
    row.append(title, meta);
    container.append(row);
  }
}

function loadSymbol(symbol) {
  symbol = symbol.toUpperCase();
  if (!validSymbol(symbol)) {
    message($("notice"), "Invalid ticker symbol.", true);
    return;
  }
  currentSymbol = symbol;
  const version = ++requestVersion;
  $("symbol").textContent = symbol;
  $("company").textContent = "Loading market data…";
  for (const id of ["exchange", "price", "previous", "volume", "market-cap", "change", "sector", "industry"]) $(id).textContent = "—";
  $("quote-meta").textContent = "";
  $("chart").style.display = "none";
  $("chart-start").textContent = "";
  $("chart-end").textContent = "";
  for (const id of ["chart-message", "description", "fundamentals", "news"]) message($(id), "Loading…");
  $("search-results").replaceChildren();
  renderWatchlist();
  const encoded = encodeURIComponent(symbol);
  for (const [endpoint, render, target] of [
    ["quote", setQuote, "company"],
    ["history", setChart, "chart-message"],
    ["profile", setProfile, "description"],
    ["income", setIncome, "fundamentals"],
    ["news", setNews, "news"]
  ]) {
    get(`/api/${endpoint}/${encoded}`).then(data => {
      if (version === requestVersion) render(data);
    }).catch(error => {
      if (version === requestVersion) message($(target), error.message, true);
    });
  }
}

$("search-form").addEventListener("submit", async event => {
  event.preventDefault();
  const query = $("search").value.trim();
  if (!query) return;
  const container = $("search-results");
  message(container, "Searching…");
  try {
    const results = await get(`/api/search?q=${encodeURIComponent(query)}`);
    container.replaceChildren();
    if (!results.length) {
      message(container, "No matches found.");
      return;
    }
    for (const result of results.slice(0, 10)) {
      if (!result.symbol || !validSymbol(result.symbol.toUpperCase())) continue;
      const button = document.createElement("button");
      button.type = "button";
      button.className = "search-result";
      button.textContent = result.symbol;
      const name = document.createElement("span");
      name.textContent = result.name || "";
      button.append(name);
      button.addEventListener("click", () => loadSymbol(result.symbol));
      container.append(button);
    }
    if (!container.childElementCount) message(container, "No supported symbols found.");
  } catch (error) {
    message(container, error.message, true);
  }
});

$("watch-button").addEventListener("click", () => updateWatchlist(currentSymbol, !watchlist.includes(currentSymbol)));

let endpointCatalog = [];
let selectedEndpoint = null;

async function loadEndpointCatalog() {
  const count = $("endpoint-count");
  try {
    const payload = await get("/api/explorer/catalog");
    endpointCatalog = (payload.endpoints || []).filter(item => item.path && item.method);
    count.textContent = endpointCatalog.length + " ENDPOINTS";
    renderEndpointList();
  } catch (error) {
    count.textContent = "CATALOG UNAVAILABLE";
    message($("endpoint-list"), error.message, true);
  }
}

function renderEndpointList() {
  const list = $("endpoint-list");
  list.replaceChildren();
  const term = $("endpoint-search").value.trim().toLowerCase();
  const service = $("explorer-service").value;
  const filtered = endpointCatalog.filter(item =>
    (service === "all" || item.service === service) &&
    [item.path, item.summary, item.service, item.method].join(" ").toLowerCase().includes(term));
  for (const item of filtered) {
    const button = document.createElement("button");
    button.type = "button";
    button.className = "endpoint-item";
    button.classList.toggle("selected", selectedEndpoint === item);
    const method = document.createElement("strong");
    method.textContent = item.method;
    const path = document.createElement("span");
    path.textContent = item.path;
    const serviceTag = document.createElement("small");
    serviceTag.textContent = item.service.toUpperCase() + " · " + (item.summary || "");
    button.append(method, path, serviceTag);
    button.addEventListener("click", () => selectEndpoint(item));
    list.append(button);
  }
  if (!filtered.length) message(list, "No endpoints match this filter.");
}

function selectEndpoint(item) {
  selectedEndpoint = item;
  $("endpoint-description").textContent = item.service.toUpperCase() + " · " + item.method + " " + item.path + " · " + (item.summary || "");
  const fields = $("endpoint-parameters");
  fields.replaceChildren();
  for (const parameter of item.parameters || []) {
    const label = document.createElement("label");
    label.textContent = parameter.name + (parameter.required ? " *" : "") + " (" + (parameter.in || "query") + ")";
    const input = document.createElement("input");
    input.name = parameter.name;
    input.dataset.location = parameter.in || "query";
    input.required = Boolean(parameter.required);
    input.placeholder = parameter.description || parameter.name;
    const schema = parameter.schema || {};
    if (schema.default !== undefined) input.value = schema.default;
    else if (schema.type === "integer" || schema.type === "number") input.type = "number";
    else if (schema.type === "boolean") input.type = "text";
    if (schema.enum) {
      const select = document.createElement("select");
      for (const value of schema.enum) {
        const option = document.createElement("option");
        option.value = value;
        option.textContent = value;
        select.append(option);
      }
      select.name = parameter.name;
      select.dataset.location = parameter.in || "query";
      select.required = Boolean(parameter.required);
      label.append(select);
    } else label.append(input);
    fields.append(label);
  }
  const hasBody = item.method === "POST" || (item.requestBody && Object.keys(item.requestBody).length > 0);
  $("body-label").hidden = !hasBody;
  $("endpoint-body").value = "{}";
  $("endpoint-result").textContent = "Ready.";
  renderEndpointList();
}

$("endpoint-search").addEventListener("input", renderEndpointList);
$("explorer-service").addEventListener("change", renderEndpointList);
$("endpoint-form").addEventListener("submit", async event => {
  event.preventDefault();
  if (!selectedEndpoint) return;
  const params = {};
  for (const input of $("endpoint-parameters").querySelectorAll("input,select")) {
    if (input.value !== "") params[input.name] = input.value;
  }
  let body = {};
  if (!$("body-label").hidden) {
    try { body = JSON.parse($("endpoint-body").value || "{}"); }
    catch { message($("endpoint-result"), "Request body must be valid JSON.", true); return; }
  }
  message($("endpoint-result"), "Request running…");
  try {
    const response = await fetch("/api/explorer/query", {
      method: "POST",
      headers: {"Accept": "application/json", "Content-Type": "application/json"},
      body: JSON.stringify({service: selectedEndpoint.service, method: selectedEndpoint.method,
        path: selectedEndpoint.path, params, body})
    });
    const text = await response.text();
    let formatted = text;
    try { formatted = JSON.stringify(JSON.parse(text), null, 2); } catch {}
    $("endpoint-result").textContent = "HTTP " + response.status + "\\n" + formatted;
    $("endpoint-result").classList.toggle("error", !response.ok);
  } catch (error) {
    message($("endpoint-result"), error.message, true);
  }
});

function renderCommandResult(result) {
  const output = $("command-output");
  output.textContent = JSON.stringify(result, null, 2);
  output.classList.remove("error");
  if (result.symbol && result.command.startsWith("DES")) loadSymbol(result.symbol);
}

$("command-form").addEventListener("submit", async event => {
  event.preventDefault();
  const command = $("terminal-command").value.trim();
  if (!command) return;
  message($("command-output"), "Executing…");
  try {
    const response = await fetch("/api/command", {
      method: "POST",
      headers: {"Accept": "application/json", "Content-Type": "application/json"},
      body: JSON.stringify({command})
    });
    const result = await response.json();
    if (!response.ok) throw new Error(result.message || `Command failed (HTTP ${response.status})`);
    renderCommandResult(result);
  } catch (error) {
    message($("command-output"), error.message, true);
  }
});

$("terminal-command").addEventListener("keydown", event => {
  if (event.key === "Escape") $("terminal-command").value = "";
});

loadWatchlist();
renderWatchlist();
loadSymbol(currentSymbol);
loadEndpointCatalog();
