async function runDownload(tabId) {
  await chrome.scripting.executeScript({
    target: { tabId },
    func: downloadStatus,
  });
}

async function downloadInActiveTab(tab) {
  if (!tab?.id || !tab.url?.startsWith('https://web.whatsapp.com')) {
    return;
  }
  await runDownload(tab.id);
}

chrome.action.onClicked.addListener(downloadInActiveTab);

chrome.commands.onCommand.addListener(async (command) => {
  if (command !== 'download-status') return;
  const [tab] = await chrome.tabs.query({ active: true, currentWindow: true });
  await downloadInActiveTab(tab);
});

async function downloadStatus() {
  const video = document.querySelector('video');
  if (!video) {
    alert('No <video> found — click the status so it plays.');
    return;
  }
  const url = video.src || video.currentSrc;
  if (!url) {
    alert('Video has no src yet — wait until it plays.');
    return;
  }
  const res = await fetch(url);
  if (!res.ok) throw new Error('Fetch failed: ' + res.status);
  const blob = await res.blob();
  const blobUrl = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = blobUrl;
  a.download = 'whatsapp-status.mp4';
  a.click();
  URL.revokeObjectURL(blobUrl);
}
