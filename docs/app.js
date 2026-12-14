"use strict";

App.QRCODE_GENERATORS = ["local", "zxing"];
App.DEFAULT_QRCODE_GENERATOR = "local";

App.ERROR_CORRECTION_LEVELS = ["L", "M", "Q", "H"];
App.DEFAULT_ERROR_CORRECTION_LEVEL = "M";

App.LOCAL_STORAGE_FAVORITES = "favorites";
App.LOCAL_STORAGE_GENERATOR = "generator";
App.LOCAL_STORAGE_CORRECTION_LEVEL = "correction-level";

window.onload = function() {
  window.app = new App();
};

function decodeHash(hash) {
  try {
    return decodeURIComponent(hash.substr(1));
  } catch (error) {
    // Malformed escape sequence in a hand-crafted URL: keep the raw text
    return hash.substr(1);
  }
}

function storageGet(key) {
  try {
    return localStorage.getItem(key);
  } catch (error) {
    // Storage access can throw (private mode, quota): fall back to defaults
    return null;
  }
}

function storageSet(key, value) {
  try {
    localStorage.setItem(key, value);
  } catch (error) {
    // Storage access can throw (private mode, quota): the in-memory state still works
  }
}

function App() {
  this.initElements();
  this.initServiceWorker();
  this.initPWA();
  this.initDropdowns();
  this.initGenerators();
  this.initCorrectionLevels();
  this.initFavorites();
  this.initInput();
  this.onHashChange();
}

App.prototype.initElements = function() {
  this.input = document.getElementById("input");
  this.container = document.getElementById("container");
  this.favoriteToggle = document.getElementById("favorite-toggle");
  this.favoritesDropdown = document.getElementById("favorites-dropdown");
  this.favoritesContainer = document.getElementById("favorites-container");
  this.favoriteTemplate = document.getElementById("template-favorite-item");
  this.progress = document.getElementById("progress");
};

App.prototype.initDropdowns = function() {
  var closeDropdowns = function(target) {
    var open = document.querySelectorAll("details[open]");
    for (var i = 0; i < open.length; i++) {
      if (!target || !open[i].contains(target)) {
        open[i].removeAttribute("open");
      }
    }
  };
  document.addEventListener("click", function(event) {
    closeDropdowns(event.target);
  });
  document.addEventListener("keydown", function(event) {
    if (event.key === "Escape") {
      closeDropdowns(null);
    }
  });
};

App.prototype.initServiceWorker = function() {
  if ("serviceWorker" in navigator) {
    navigator.serviceWorker
      .register("sw.js", { scope: "./" })
      .then(function(registration) {
        console.log("Service Worker Registered");
      })
      .catch(function(err) {
        console.log("Service Worker Registration Failed: ", err);
      });
    navigator.serviceWorker.ready.then(function(registration) {
      console.log("Service Worker Ready");
    });
  }

  window.addEventListener("online", this.renderQrCode.bind(this));
};

App.prototype.initPWA = function() {
  window.addEventListener("beforeinstallprompt", this.beforeInstallPrompt.bind(this));
  document.getElementById("pwa-install").addEventListener("click", this.promptPWA.bind(this), false);
};

App.prototype.beforeInstallPrompt = function(event) {
  event.preventDefault();
  this.PWA = event;
  Utils.show(document.getElementById("pwa"));
};

App.prototype.promptPWA = function(event) {
  this.PWA.prompt();
  this.PWA.userChoice.then(function(result) {
    console.log("PWA result:", result);
    Utils.hide(document.getElementById("pwa"));
  });
  event.preventDefault();
  event.stopPropagation();
};

App.prototype.initFavorites = function() {
  this.favorites = this.getFavorites();
  for (var i = 0; i < this.favorites.length; i++) {
    this.addFavoriteNode(this.favorites[i]);
  }
  this.favoriteToggle.addEventListener("click", this.toggleFavorite.bind(this), false);
};

App.prototype.toggleFavorite = function(event) {
  const value = this.input.value;
  if (this.favorites.indexOf(value) !== -1) {
    this.removeFavorite(value);
  } else {
    this.addFavorite(value);
  }
};

App.prototype.isFavorite = function(favorite) {
  return this.favorites.indexOf(favorite) !== -1;
};

App.prototype.addFavorite = function(favorite) {
  this.favorites.unshift(favorite);
  this.addFavoriteNode(favorite);
  this.setFavorites(this.favorites);
  this.renderInput();
};

App.prototype.addFavoriteNode = function(favorite) {
  const item = Utils.inflate(this.favoriteTemplate);
  const span = item.querySelector("[favorite-item]");
  span.textContent = favorite;
  span.setAttribute("favorite-item", favorite);
  item.href = "#" + encodeURIComponent(favorite);
  const remove = item.querySelector("button.btn-close");
  remove.addEventListener(
    "click",
    function(event) {
      event.preventDefault();
      this.removeFavorite(favorite);
      if (this.favorites.length === 0) {
        this.favoritesDropdown.removeAttribute("open");
      }
    }.bind(this)
  );
  this.favoritesContainer.insertBefore(item, this.favoritesContainer.children[1]);
};

App.prototype.removeFavorite = function(favorite) {
  const index = this.favorites.indexOf(favorite);
  if (index !== -1) {
    this.favorites.splice(index, 1);
  }
  this.removeFavoriteNode(favorite);
  this.setFavorites(this.favorites);
  this.renderInput();
};

App.prototype.removeFavoriteNode = function(favorite) {
  const items = this.favoritesContainer.querySelectorAll("[favorite-item]");
  for (var i = 0; i < items.length; i++) {
    const item = items[i];
    if (item.getAttribute("favorite-item") == favorite) {
      this.favoritesContainer.removeChild(item.parentNode);
      // One removal takes one node, matching the single-entry splice in removeFavorite
      break;
    }
  }
};

App.prototype.setFavorites = function(favorites) {
  storageSet(App.LOCAL_STORAGE_FAVORITES, JSON.stringify(favorites));
};

App.prototype.getFavorites = function() {
  try {
    const favorites = JSON.parse(storageGet(App.LOCAL_STORAGE_FAVORITES) || "[]");
    return Array.isArray(favorites) ? favorites : [];
  } catch (error) {
    // Corrupted storage should not prevent the app from starting
    return [];
  }
};

App.prototype.initGenerators = function() {
  const generators = document.querySelectorAll("[data-generator]");
  for (let i = 0; i < generators.length; i++) {
    const generator = generators[i];
    const value = generator.getAttribute("data-generator");
    generator.addEventListener("click", this.selectGenerator.bind(this, value), false);
  }

  const docs = document.querySelectorAll("[data-generator-url]");
  for (let i = 0; i < docs.length; i++) {
    const doc = docs[i];
    const url = doc.getAttribute("data-generator-url");
    doc.addEventListener(
      "click",
      function(event) {
        window.open(url, "_blank");
        event.preventDefault();
        event.stopPropagation();
      },
      false
    );
  }

  this.renderGenerators();
};

App.prototype.selectGenerator = function(generator, event) {
  this.setGenerator(generator);
  this.renderGenerators();
  this.renewQrCode();
  event.preventDefault();
  event.stopPropagation();
};

App.prototype.renderGenerators = function() {
  const generator = this.getGenerator();
  const entries = document.querySelectorAll("[data-generator]");
  for (let i = 0; i < entries.length; i++) {
    const entry = entries[i];
    if (generator == entry.getAttribute("data-generator")) {
      entry.classList.add("active");
    } else {
      entry.classList.remove("active");
    }
  }
};

App.prototype.setGenerator = function(generator) {
  storageSet(App.LOCAL_STORAGE_GENERATOR, generator);
};

App.prototype.getGenerator = function() {
  const generator = storageGet(App.LOCAL_STORAGE_GENERATOR);
  return App.QRCODE_GENERATORS.indexOf(generator) !== -1 ? generator : App.DEFAULT_QRCODE_GENERATOR;
};

App.prototype.renderQrCode = function() {
  const data = this.input.value;
  const encodedData = encodeURIComponent(this.input.value);
  const correction = this.getCorrectionLevel();
  const containerSize = this.container.clientWidth;
  this.container.setAttribute("title", data);
  switch (this.getGenerator()) {
    case "local":
      this.qrcode =
        this.qrcode ||
        new QRCode(this.container, {
          width: 1024,
          height: 1024,
          correctLevel: this.parseCorrectionLevel(correction)
        });
      try {
        this.qrcode.makeCode(data);
        this.renderState(true);
      } catch (error) {
        this.renderState(false);
      }
      break;
    case "zxing":
      const zxing = this.createSafeImage();
      zxing.src = "https://zxing.org/w/chart?cht=qr&chs=" + containerSize + "x" + containerSize + "&chld=" + correction + "&choe=UTF-8&chl=" + encodedData;
      break;
  }
};

App.prototype.createSafeImage = function() {
  const img = this.container.querySelector("img");
  if (img) {
    return img;
  }
  const image = this.container.appendChild(document.createElement("img"));
  image.style.visibility = "hidden";
  image.onload = function() {
    image.style.visibility = "visible";
    this.renderState(true);
  }.bind(this);
  image.onerror = function() {
    image.style.visibility = "hidden";
    this.renderState(false);
  }.bind(this);
  return image;
};

App.prototype.renderState = function(success) {
  Utils.hide(this.progress);
  if (success) {
    this.container.classList.remove("error");
  } else {
    this.container.classList.add("error");
  }
};

App.prototype.renewQrCode = function() {
  Utils.show(this.progress);

  // Clear local QrCode
  if (this.qrcode) {
    this.qrcode.clear();
    this.qrcode = null;
  }

  // Remove previous canvas/images
  this.container.innerHTML = "";
  this.container.appendChild(this.progress);

  this.renderQrCode();
};

App.prototype.initInput = function() {
  this.input.addEventListener("input", this.onInputChange.bind(this));
  window.addEventListener("hashchange", this.onHashChange.bind(this));
};

App.prototype.onHashChange = function() {
  this.input.value = decodeHash(window.location.hash);
  this.renderInput();
  this.renderQrCode();
};

App.prototype.onInputChange = function() {
  // replaceState keeps one history entry per page instead of one per keystroke
  const url = this.input.value ? "#" + encodeURIComponent(this.input.value) : location.pathname + location.search;
  history.replaceState(null, "", url);
  this.renderInput();
  this.renderQrCode();
};

App.prototype.renderInput = function() {
  const data = this.input.value;
  this.input.setAttribute("rows", (data.match(/\n/g) || []).length + 1);
  if (this.isFavorite(data)) {
    this.input.classList.add("favorite");
  } else {
    this.input.classList.remove("favorite");
  }
  if (data.length == 0) {
    this.favoriteToggle.setAttribute("disabled", "true");
  } else {
    this.favoriteToggle.removeAttribute("disabled");
  }
};

App.prototype.initCorrectionLevels = function() {
  const levels = document.querySelectorAll("[data-correction-level]");
  for (let i = 0; i < levels.length; i++) {
    const level = levels[i];
    const value = level.getAttribute("data-correction-level");
    level.addEventListener("click", this.selectCorrectionLevel.bind(this, value), false);
  }
  this.renderCorrectionLevels();
};

App.prototype.selectCorrectionLevel = function(level, event) {
  this.setCorrectionLevel(level);
  this.renderCorrectionLevels();
  this.renewQrCode();
  event.preventDefault();
  event.stopPropagation();
};

App.prototype.renderCorrectionLevels = function() {
  const level = this.getCorrectionLevel();
  const entries = document.querySelectorAll("[data-correction-level]");
  for (let i = 0; i < entries.length; i++) {
    const entry = entries[i];
    if (level == entry.getAttribute("data-correction-level")) {
      entry.classList.add("active");
    } else {
      entry.classList.remove("active");
    }
  }
};

App.prototype.setCorrectionLevel = function(level) {
  storageSet(App.LOCAL_STORAGE_CORRECTION_LEVEL, level);
};

App.prototype.getCorrectionLevel = function() {
  const level = storageGet(App.LOCAL_STORAGE_CORRECTION_LEVEL);
  return App.ERROR_CORRECTION_LEVELS.indexOf(level) !== -1 ? level : App.DEFAULT_ERROR_CORRECTION_LEVEL;
};

App.prototype.parseCorrectionLevel = function(raw) {
  switch (raw) {
    case "L":
      return QRCode.CorrectLevel.L;
    case "M":
      return QRCode.CorrectLevel.M;
    case "Q":
      return QRCode.CorrectLevel.Q;
    case "H":
      return QRCode.CorrectLevel.H;
    default:
      return QRCode.CorrectLevel.M;
  }
};

function Utils() {}

Utils.inflate = function(template) {
  if (template.content) {
    return document.importNode(template.content, true).firstElementChild;
  } else {
    return document.importNode(template.firstElementChild, true);
  }
};

Utils.show = function(element) {
  element && element.removeAttribute("hidden");
};

Utils.hide = function(element) {
  element && element.setAttribute("hidden", "true");
};

