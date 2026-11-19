(function () {
  var script = document.currentScript;
  if (!script) return;
  var projectId = script.getAttribute("data-project-id");
  var accent = script.getAttribute("data-accent") || "#1f6f54";
  var api = script.getAttribute("data-api") || new URL(script.src, window.location.href).origin;

  var style = document.createElement("style");
  style.textContent = [
    ".pp-widget-btn{position:fixed;right:20px;bottom:20px;z-index:2147483000;border:0;border-radius:999px;padding:12px 16px;font:600 15px/1.2 Georgia,serif;color:#fff;cursor:pointer;box-shadow:0 10px 30px rgba(16,24,22,.18)}",
    ".pp-widget-panel{position:fixed;right:20px;bottom:76px;z-index:2147483000;width:min(380px,calc(100vw - 24px));background:#fff;color:#17211b;border:1px solid #e4e7e3;border-radius:16px;box-shadow:0 18px 50px rgba(16,24,22,.16);font:16px/1.45 Georgia,serif;overflow:hidden}",
    ".pp-widget-panel header{padding:16px 16px 8px;font-weight:700}",
    ".pp-widget-panel form{display:flex;flex-direction:column;gap:8px;padding:0 16px 16px}",
    ".pp-widget-panel label{font-size:13px;color:#5e6b64}",
    ".pp-widget-panel input,.pp-widget-panel textarea,.pp-widget-panel select{width:100%;box-sizing:border-box;border:1px solid #d9ded8;border-radius:10px;padding:10px;font:inherit}",
    ".pp-widget-panel textarea{min-height:96px;resize:vertical}",
    ".pp-widget-panel button[type=submit]{border:0;border-radius:10px;padding:11px;color:#fff;font:600 15px/1 inherit;cursor:pointer}",
    ".pp-widget-note{padding:8px 16px 16px;color:#1f6f54}",
    ".pp-honeypot{position:absolute;left:-9999px;height:0;width:0;opacity:0}"
  ].join("");
  document.head.appendChild(style);

  var button = document.createElement("button");
  button.className = "pp-widget-btn";
  button.type = "button";
  button.textContent = "Feedback";
  button.style.background = accent;

  var panel = document.createElement("section");
  panel.className = "pp-widget-panel";
  panel.hidden = true;
  panel.innerHTML = [
    "<header>Send a note to the team</header>",
    "<form>",
    "<label>What is this?<select name='kind'><option value='FEATURE_REQUEST'>Feature request</option><option value='BUG'>Bug report</option><option value='GENERAL'>General feedback</option><option value='SUPPORT_QUESTION'>Support question</option></select></label>",
    "<label>Name<input name='name' required maxlength='160'></label>",
    "<label>Email<input name='email' type='email' required maxlength='255'></label>",
    "<label>Product area<select name='productAreaChoice'><option value=''>Optional</option><option value='__new'>Other</option></select></label>",
    "<label class='pp-new-area' hidden>New area<input name='productAreaNew' maxlength='120'></label>",
    "<label>What happened?<textarea name='description' required minlength='10' maxlength='5000'></textarea></label>",
    "<input class='pp-honeypot' name='companyWebsite' tabindex='-1' autocomplete='off'>",
    "<button type='submit'>Send</button>",
    "</form>",
    "<p class='pp-widget-note' hidden></p>"
  ].join("");
  var submit = panel.querySelector("button[type=submit]");
  submit.style.background = accent;

  var areaChoice = panel.querySelector("select[name='productAreaChoice']");
  var newArea = panel.querySelector(".pp-new-area");
  areaChoice.addEventListener("change", function () {
    newArea.hidden = areaChoice.value !== "__new";
  });
  fetch(api + "/api/public/projects/" + encodeURIComponent(projectId) + "/areas")
    .then(function (response) { return response.ok ? response.json() : []; })
    .then(function (areas) {
      (areas || []).forEach(function (area) {
        var option = document.createElement("option");
        option.value = area;
        option.textContent = area;
        areaChoice.insertBefore(option, areaChoice.lastElementChild);
      });
    })
    .catch(function () {});

  button.addEventListener("click", function () {
    panel.hidden = !panel.hidden;
  });

  panel.querySelector("form").addEventListener("submit", function (event) {
    event.preventDefault();
    var form = event.target;
    var note = panel.querySelector(".pp-widget-note");
    submit.disabled = true;
    fetch(api + "/api/public/feedback", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        projectId: projectId,
        name: form.name.value,
        email: form.email.value,
        productArea: form.productAreaChoice.value === "__new" ? form.productAreaNew.value : form.productAreaChoice.value,
        description: form.description.value,
        kind: form.kind.value,
        companyWebsite: form.companyWebsite.value,
        title: form.description.value.slice(0, 80)
      })
    }).then(function (response) {
      return response.json().then(function (body) {
        if (!response.ok) throw new Error(body.message || "Could not send feedback");
        form.hidden = true;
        note.hidden = false;
        note.textContent = body.message || "Thanks, we received your note.";
      });
    }).catch(function (error) {
      note.hidden = false;
      note.textContent = error.message;
    }).finally(function () {
      submit.disabled = false;
    });
  });

  document.body.appendChild(panel);
  document.body.appendChild(button);
})();
