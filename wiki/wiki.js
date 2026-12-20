"use strict";

const data = window.WIKI_DATA;
const categories = [
  { id: "dungeon", name: "Dungeon", description: "Room roles and room sizes", icon: "▦", tone: "#cbd4b8" },
  { id: "enemies", name: "Enemies", description: "Room mobs, elites and bosses", icon: "⚔", tone: "#dd927f" },
  { id: "runes", name: "Runes", description: "Registered Runes and their groups", icon: "✦", tone: "#b9c2f3" },
  { id: "items", name: "Items & equipment", description: "Mod items and starter selections", icon: "▣", tone: "#d7b77e" },
  { id: "character", name: "Character", description: "Classes, traits and primary stats", icon: "♟", tone: "#c6e28a" },
  { id: "events", name: "Events", description: "Dungeon event types and weights", icon: "◇", tone: "#c8a0d7" },
  { id: "effects", name: "Status effects", description: "Registered stacking effects", icon: "✳", tone: "#e4a873" },
];
const byCategory = Object.fromEntries(categories.map(category => [category.id, category]));
const counts = Object.fromEntries(categories.map(category => [category.id, data.entries.filter(entry => entry.category === category.id).length]));
const byId = new Map(data.entries.map(entry => [entry.id, entry]));
const $ = id => document.getElementById(id);
const state = { category: "all", query: "", limit: 12 };

function make(tag, className, text) {
  const el = document.createElement(tag);
  if (className) el.className = className;
  if (text !== undefined) el.textContent = text;
  return el;
}

function sprite(entry) {
  if (!entry?.icon) return null;
  const el = make("span", "sprite");
  for (const key of [entry.icon, entry.halo].filter(Boolean)) {
    const img = make("img");
    img.src = data.assets[key];
    img.alt = "";
    img.setAttribute("aria-hidden", "true");
    el.append(img);
  }
  return el;
}

function categoryIcon(category, containerClass = "category-icon") {
  const el = make("span", containerClass);
  el.setAttribute("aria-hidden", "true");
  el.style.setProperty("--tone", category.tone);
  const asset = category.id === "runes" ? byId.get("runes:flow") ?? data.entries.find(e => e.category === "runes") :
    category.id === "items" ? byId.get("items:torch_off") :
    category.id === "enemies" ? byId.get("enemies:grave_knight") :
    category.id === "events" ? byId.get("events:jammed_chest") : null;
  if (asset?.icon) el.append(sprite(asset));
  else el.textContent = category.icon;
  return el;
}

function updateNavigation() {
  document.querySelectorAll("[data-category]").forEach(el => {
    const active = el.dataset.category === state.category;
    el.classList.toggle("active", active);
    el.setAttribute("aria-pressed", String(active));
  });
}

function navigate(category, scroll = true) {
  state.category = category;
  state.query = "";
  $("search").value = "";
  state.limit = 12;
  renderCatalog();
  if (scroll) $("catalog").scrollIntoView({ behavior: "smooth", block: "start" });
}

function navItem(id, label, icon, count) {
  const button = make("button", "nav-item");
  button.type = "button";
  button.dataset.category = id;
  button.append(make("span", "nav-symbol", icon), make("span", "", label));
  if (count !== undefined) button.append(make("span", "nav-count", String(count)));
  button.addEventListener("click", () => {
    if (id === "all") {
      navigate("all", false);
      $("home").scrollIntoView({ behavior: "smooth" });
    } else navigate(id);
  });
  return button;
}

function renderNavigation() {
  const nav = $("navigation");
  nav.append(navItem("all", "Home", "⌂"), make("div", "nav-label", "Game content"));
  for (const category of categories) nav.append(navItem(category.id, category.name, category.icon, counts[category.id]));
}

function renderCategories() {
  const grid = $("category-grid");
  for (const category of categories) {
    const button = make("button", "category-card");
    button.type = "button";
    button.dataset.category = category.id;
    button.style.setProperty("--tone", category.tone);
    const copy = make("div", "category-card-copy");
    copy.append(make("h3", "", category.name), make("p", "", category.description), make("span", "card-count", counts[category.id] + " entries"));
    button.append(categoryIcon(category), copy, make("span", "card-arrow", "→"));
    button.addEventListener("click", () => navigate(category.id));
    grid.append(button);
  }
}

function renderFilters() {
  const filters = $("filters");
  for (const category of [{id:"all", name:"All"}, ...categories]) {
    const button = make("button", "filter", category.name);
    button.type = "button";
    button.dataset.category = category.id;
    button.addEventListener("click", () => {
      state.category = category.id;
      state.limit = 12;
      renderCatalog();
    });
    filters.append(button);
  }
}

function openEntry(entry) {
  const category = byCategory[entry.category];
  $("entry-type").textContent = category.name + (entry.group ? " / " + entry.group : "");
  $("entry-title").textContent = entry.name;
  $("entry-detail").textContent = entry.detail;
  $("entry-icon").replaceChildren(sprite(entry) ?? categoryIcon(category, "entry-icon"));
  const link = $("entry-source");
  link.href = data.repo + "/blob/" + data.sourceRef + "/" + entry.source;
  link.textContent = entry.source.split("/").pop() + " ↗";
  $("entry-dialog").showModal();
}

function entryCard(entry) {
  const category = byCategory[entry.category];
  const button = make("button", "entry");
  button.type = "button";
  button.title = entry.name + " — " + entry.detail;
  const copy = make("span", "entry-copy");
  copy.append(make("strong", "", entry.name), make("small", "", entry.detail));
  button.append(sprite(entry) ?? categoryIcon(category, "entry-icon"), copy, make("span", "entry-arrow", "›"));
  button.addEventListener("click", () => openEntry(entry));
  return button;
}

function renderCatalog() {
  const query = state.query.trim().toLowerCase();
  $("categories").hidden = Boolean(query);
  const matches = data.entries.filter(entry => {
    if (state.category !== "all" && entry.category !== state.category) return false;
    const value = [entry.name, entry.detail, entry.id, byCategory[entry.category].name, entry.group ?? ""].join(" ").toLowerCase();
    return query.split(/\s+/).every(term => value.includes(term));
  });
  $("catalog-heading").textContent = state.category === "all" ? "Game catalog" : byCategory[state.category].name;
  $("catalog-description").textContent = query ? 'Search results for "' + state.query.trim() + '"' :
    state.category === "all" ? "Entries extracted from the current source snapshot." : byCategory[state.category].description;
  $("result-count").textContent = matches.length + (matches.length === 1 ? " entry" : " entries");
  const list = $("catalog-list");
  list.replaceChildren(...matches.slice(0,state.limit).map(entryCard));
  if (!matches.length) list.append(make("p", "empty-state", "No matching entries. Try a different search or category."));
  $("show-more").hidden = matches.length <= state.limit;
  updateNavigation();
}

function renderHero() {
  $("game-logo").src = data.assets[data.logo];
  const runes = data.entries.filter(entry => entry.category === "runes");
  $("rune-count").textContent = runes.length;
  const curated = ["might", "guard", "harvest", "fortune", "flow", "execution"]
    .map(id => byId.get("runes:" + id)).filter(Boolean);
  const items = [...curated, ...runes.filter(entry => !curated.includes(entry))].slice(0,6);
  const hero = $("hero-runes");
  items.forEach(entry => {
    const button = make("button", "rune-cell");
    button.type = "button";
    button.title = entry.name;
    button.setAttribute("aria-label", entry.name + " Rune");
    button.append(sprite(entry) ?? make("span", "", "✦"));
    button.addEventListener("click", () => openEntry(entry));
    hero.append(button);
  });
  $("view-runes").addEventListener("click", () => navigate("runes"));
}

$("version").textContent = data.version;
$("runtime").textContent = "Minecraft " + data.minecraft + " · Forge " + data.forge;
$("catalog-count").textContent = data.entries.length + " catalog entries";
$("snapshot-link").textContent = "Source snapshot · " + data.sourceRef.slice(0,7) + " ↗";
$("snapshot-link").href = data.repo + "/commit/" + data.sourceRef;
$("top-source").href = data.repo;
$("source-sidebar").href = data.repo;

$("search").addEventListener("input", event => {
  state.query = event.target.value;
  state.category = "all";
  state.limit = 12;
  renderCatalog();
});
$("search").addEventListener("keydown", event => {
  if (event.key === "Enter") $("catalog").scrollIntoView({behavior:"smooth"});
});
document.addEventListener("keydown", event => {
  if ((event.ctrlKey || event.metaKey) && event.key.toLowerCase() === "k") {
    event.preventDefault();
    $("search").focus();
  }
});
$("show-more").addEventListener("click", () => {
  state.limit += 24;
  renderCatalog();
});
$("close-dialog").addEventListener("click", () => $("entry-dialog").close());
$("entry-dialog").addEventListener("click", event => {
  if (event.target === $("entry-dialog")) {
    const bounds = event.target.getBoundingClientRect();
    if (event.clientX < bounds.left || event.clientX > bounds.right ||
        event.clientY < bounds.top || event.clientY > bounds.bottom) event.target.close();
  }
});
renderHero();
renderNavigation();
renderCategories();
renderFilters();
renderCatalog();
