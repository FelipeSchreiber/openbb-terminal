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
loadWatchlist();
renderWatchlist();
loadSymbol(currentSymbol);
