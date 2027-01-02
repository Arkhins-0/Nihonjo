// Shows the version and file sizes from the latest GitHub release. The buttons themselves go to
// /download/<file> on this site (api/download.js), which starts the download directly.
(function () {
  "use strict";

  var REPO = "Arkhins-0/Nihonjo";

  // Which release file each button wants. Names come from .github/workflows/build-all.yml.
  var MATCHERS = {
    "apk": function (n) { return /\.apk$/i.test(n) && !/debug/i.test(n); },
    "msi": function (n) { return /\.msi$/i.test(n); },
    "win-zip": function (n) { return /windows.*\.zip$/i.test(n); },
    "dmg-arm": function (n) { return /-arm.*\.dmg$/i.test(n); },
    "dmg-intel": function (n) { return /-intel.*\.dmg$/i.test(n); },
    "appimage": function (n) { return /\.appimage$/i.test(n); }
  };

  // Sent back here by /download/<file> when that file isn't released yet.
  var soon = new URLSearchParams(location.search).get("soon");
  var soonNote = document.getElementById("dl-soon");
  if (soon && soonNote) soonNote.hidden = false;

  fetch("https://api.github.com/repos/" + REPO + "/releases/latest", {
    headers: { "Accept": "application/vnd.github+json" }
  })
    .then(function (res) {
      if (!res.ok) throw new Error("GitHub API " + res.status);
      return res.json();
    })
    .then(function (release) {
      var assets = release.assets || [];

      document.querySelectorAll("[data-asset]").forEach(function (link) {
        var match = MATCHERS[link.getAttribute("data-asset")];
        var asset = match && assets.find(function (a) { return match(a.name); });
        if (asset) {
          var mb = asset.size / (1024 * 1024);
          link.title = asset.name + " (" + mb.toFixed(0) + " MB)";
        }
      });

      var text = document.getElementById("dl-version-text");
      if (text && release.tag_name) {
        var date = release.published_at ? new Date(release.published_at) : null;
        text.textContent = "Version " + release.tag_name.replace(/^v/i, "") +
          (date ? " · " + date.toLocaleDateString(undefined, { year: "numeric", month: "short", day: "numeric" }) : "");
      }
    })
    .catch(function () {
      // No release yet or GitHub unreachable: the buttons still work through /download/<file>.
    });
})();
