// Shared behaviour for every page: mobile menu, header border on scroll, hero replay.
(function () {
  "use strict";

  var toggle = document.querySelector(".menu-toggle");
  var links = document.getElementById("nav-links");
  if (toggle && links) {
    toggle.addEventListener("click", function () {
      var open = links.classList.toggle("open");
      toggle.setAttribute("aria-expanded", String(open));
    });
    links.addEventListener("click", function (e) {
      if (e.target.closest("a")) {
        links.classList.remove("open");
        toggle.setAttribute("aria-expanded", "false");
      }
    });
  }

  var header = document.querySelector(".site-header");
  if (header) {
    var onScroll = function () {
      header.classList.toggle("scrolled", window.scrollY > 8);
    };
    onScroll();
    window.addEventListener("scroll", onScroll, { passive: true });
  }

  // Restart the stroke-order animation by re-inserting the strokes.
  var replay = document.getElementById("replay");
  var board = document.getElementById("board");
  if (replay && board) {
    replay.addEventListener("click", function () {
      board.querySelectorAll(".stroke").forEach(function (path) {
        path.style.animation = "none";
        void path.getBoundingClientRect();
        path.style.animation = "";
      });
    });
  }
})();
