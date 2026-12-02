'use strict';

const storageKey = 'uniswap.saved-listings';
let saved = new Map();
try {
  const entries = JSON.parse(localStorage.getItem(storageKey) || '[]');
  saved = new Map(entries.filter(entry => Array.isArray(entry) &&
    /^\d+$/.test(entry[0]) && typeof entry[1] === 'string'));
} catch {
  // Visitors with browser storage disabled can still browse listings.
}

function refreshSavedList() {
  const list = document.querySelector('[data-saved-list]');
  if (!list) return;
  list.replaceChildren();
  for (const [id, title] of saved) {
    const item = document.createElement('article');
    item.className = 'panel';
    const heading = document.createElement('h2');
    const link = document.createElement('a');
    link.href = list.dataset.itemBase + id;
    link.textContent = title;
    heading.append(link);
    const button = document.createElement('button');
    button.type = 'button';
    button.className = 'secondary';
    button.textContent = 'Remove';
    button.setAttribute('aria-label', 'Remove ' + title + ' from saved listings');
    button.addEventListener('click', () => {
      toggleSave(id, title);
      if (document.contains(button)) return;
      (list.querySelector('button') || document.querySelector('#main-content a')).focus();
    });
    item.append(heading, button);
    list.append(item);
  }
  if (!saved.size) {
    const message = document.createElement('div');
    message.className = 'empty';
    const link = document.createElement('a');
    link.href = list.dataset.itemBase.replace(/\/$/, '') + '#marketplace';
    link.textContent = 'Explore listings';
    message.append('You haven’t saved any listings. ', link);
    list.append(message);
  }
}

function refreshButtons() {
  for (const button of document.querySelectorAll('[data-save-item]')) {
    const selected = saved.has(button.dataset.saveItem);
    button.hidden = false;
    button.setAttribute('aria-pressed', selected);
    button.setAttribute('aria-label', (selected ? 'Unsave ' : 'Save ') + button.dataset.itemTitle);
    button.textContent = selected ? '♥' : '♡';
  }
}

function toggleSave(id, title) {
  const next = new Map(saved);
  if (next.has(id)) next.delete(id);
  else next.set(id, title);
  try {
    localStorage.setItem(storageKey, JSON.stringify([...next]));
  } catch {
    let status = document.querySelector('[data-storage-error]');
    if (!status) {
      status = document.createElement('p');
      status.className = 'error';
      status.dataset.storageError = '';
      status.setAttribute('role', 'alert');
      document.querySelector('main').prepend(status);
    }
    status.textContent = 'Your browser could not save this change. Check your storage settings.';
    return;
  }
  document.querySelector('[data-storage-error]')?.remove();
  saved = next;
  refreshButtons();
  refreshSavedList();
}

document.addEventListener('click', event => {
  const button = event.target.closest('[data-save-item]');
  if (button) toggleSave(button.dataset.saveItem, button.dataset.itemTitle);
});

function initializeListingImages(root) {
  for (const image of root.querySelectorAll('[data-photo]')) {
    function showPlaceholder() {
      image.hidden = true;
      const fullPhoto = image.parentElement.querySelector('[data-full-photo]');
      if (fullPhoto) fullPhoto.hidden = true;
    }
    image.addEventListener('error', showPlaceholder);
    if (image.complete && !image.naturalWidth) showPlaceholder();
  }
}

refreshButtons();
refreshSavedList();
initializeListingImages(document);

for (const input of document.querySelectorAll('[data-photo-input]')) {
  const preview = document.getElementById(input.dataset.photoInput);
  let previewUrl;
  input.addEventListener('change', () => {
    if (previewUrl) URL.revokeObjectURL(previewUrl);
    previewUrl = undefined;
    preview.hidden = true;
    preview.removeAttribute('src');
    const file = input.files[0];
    const valid = !file || (/^image\/(jpeg|png)$/.test(file.type) && file.size <= 3 * 1024 * 1024);
    input.setCustomValidity(valid ? '' : 'Choose a JPEG or PNG image up to 3 MB.');
    if (!valid) input.reportValidity();
    if (!file || !valid) return;
    previewUrl = URL.createObjectURL(file);
    preview.src = previewUrl;
    preview.hidden = false;
  });
  preview.addEventListener('error', () => {
    preview.hidden = true;
    input.setCustomValidity('This image could not be previewed. Choose another JPEG or PNG.');
    input.reportValidity();
  });
}

const marketplace = document.querySelector('#marketplace');
if (marketplace) enableMarketplaceFilters(marketplace);

function enableMarketplaceFilters(section) {
  const content = section.querySelector('[data-marketplace-content]');
  const count = section.querySelector('[data-listing-count]');
  let renderedUrl = new URL(window.location.href);
  let pendingRequest;

  async function updateFilters(url, addToHistory) {
    pendingRequest?.abort();
    const request = new AbortController();
    pendingRequest = request;
    section.setAttribute('aria-busy', 'true');

    try {
      const response = await fetch(url, { signal: request.signal });
      if (!response.ok) throw new Error('Could not load the marketplace.');
      const page = new DOMParser().parseFromString(await response.text(), 'text/html');
      if (request.signal.aborted) return;
      const nextContent = page.querySelector('#marketplace [data-marketplace-content]');
      const nextCount = page.querySelector('#marketplace [data-listing-count]');
      if (!nextContent || !nextCount) throw new Error('Could not find the marketplace results.');

      const active = document.activeElement;
      const focusKey = content.contains(active)
        ? active.dataset.filterFocus ?? active.dataset.marketplaceFilter
        : undefined;
      if (addToHistory && url.href !== window.location.href) {
        window.history.pushState(null, '', url);
      }
      content.replaceChildren(...nextContent.childNodes);
      count.textContent = nextCount.textContent;
      refreshButtons();
      initializeListingImages(content);
      if (focusKey) {
        const controls = content.querySelectorAll('[data-filter-focus], [data-marketplace-filter]');
        const replacement = [...controls].find(control =>
          (control.dataset.filterFocus ?? control.dataset.marketplaceFilter) === focusKey);
        replacement?.focus({ preventScroll: true });
      }
      renderedUrl = url;
    } catch {
      if (request.signal.aborted) return;
      if (addToHistory) window.location.assign(url);
      else window.location.reload();
    } finally {
      if (pendingRequest === request) {
        pendingRequest = undefined;
        section.removeAttribute('aria-busy');
      }
    }
  }

  content.addEventListener('click', event => {
    const link = event.target.closest('a[data-marketplace-filter]');
    if (!link || event.defaultPrevented || event.button !== 0 ||
        event.metaKey || event.ctrlKey || event.altKey || event.shiftKey) return;
    event.preventDefault();
    const url = new URL(link.href);
    for (const [name, value] of [...url.searchParams]) {
      if (!value) url.searchParams.delete(name);
    }
    updateFilters(url, true);
  });

  content.addEventListener('submit', event => {
    if (!event.target.matches('form.filters') || event.defaultPrevented) return;
    event.preventDefault();
    const url = new URL(event.target.action);
    url.search = '';
    for (const [name, value] of new FormData(event.target)) {
      if (value !== '') url.searchParams.append(name, value);
    }
    updateFilters(url, true);
  });

  window.addEventListener('popstate', () => {
    const url = new URL(window.location.href);
    if (url.pathname !== renderedUrl.pathname || url.search !== renderedUrl.search) {
      updateFilters(url, false);
    } else {
      pendingRequest?.abort();
    }
  });
}
