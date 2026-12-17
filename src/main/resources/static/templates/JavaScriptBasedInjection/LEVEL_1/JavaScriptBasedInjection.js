const directEndpoint = document.getElementById("directEndpoint");
const endpointUrl = new URL(
  getUrlForVulnerabilityLevel(),
  window.location.origin
);
endpointUrl.searchParams.set("returnTo", "https://example.com/");

directEndpoint.href = endpointUrl.href;
directEndpoint.textContent = "Open the endpoint in a new tab";
