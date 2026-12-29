function addingEventListenerToLoadImageButton() {
  document.getElementById("loadButton").addEventListener("click", function () {
    let url = getUrlForVulnerabilityLevel();
    doGetAjaxCall(
      appendResponseCallback,
      url + "?fileName=" + document.getElementById("fileName").value,
      true
    );
  });
}
addingEventListenerToLoadImageButton();

function appendResponseCallback(data) {
  let information = document.getElementById("Information");
  if (!data.isValid) {
    information.innerHTML = "Unable to Load Users";
    return;
  }
  let content = null;
  try {
    content = JSON.parse(data.content);
  } catch (e) {
    content = null;
  }
  if (
    !Array.isArray(content) ||
    content.length === 0 ||
    typeof content[0] !== "object" ||
    content[0] === null
  ) {
    // Not a table-shaped payload (an object like secret.json, or a non-JSON file read through
    // traversal). Show the raw file content as text so what was read is actually visible.
    let pre = document.createElement("pre");
    pre.textContent = data.content;
    information.replaceChildren(pre);
    return;
  }
  let tableInformation = '<table id="InfoTable">';
  for (let key in content[0]) {
    tableInformation =
      tableInformation + '<th id="InfoColumn">' + key + "</th>";
  }
  for (let index in content) {
    tableInformation = tableInformation + '<tr id="Info">';
    for (let key in content[index]) {
      tableInformation =
        tableInformation +
        '<td id="InfoColumn">' +
        content[index][key] +
        "</td>";
    }
    tableInformation = tableInformation + "</tr>";
  }
  tableInformation = tableInformation + "</table>";
  information.innerHTML = tableInformation;
}
