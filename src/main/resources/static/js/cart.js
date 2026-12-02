'use strict';

const cartStorageKey = 'uniswap.request-cart';
let cart = new Map();
try {
  const entries = JSON.parse(localStorage.getItem(cartStorageKey) || '[]');
  cart = new Map(entries.filter(entry => Array.isArray(entry) &&
    /^\d+$/.test(entry[0]) && typeof entry[1] === 'string'));
} catch {
  // Direct purchase requests are available even if browser storage is disabled.
}

const cartList = document.querySelector('[data-cart-list]');
const checkout = document.querySelector('[data-checkout]');
const cartButton = document.querySelector('[data-cart-item]');
const cartStatus = document.querySelector('[data-cart-status]');

function saveCart(next) {
  try {
    localStorage.setItem(cartStorageKey, JSON.stringify([...next]));
    cart = next;
    return true;
  } catch {
    if (cartStatus) cartStatus.textContent = 'Your browser could not save the cart change.';
    return false;
  }
}

function renderCart() {
  if (cartButton) {
    const added = cart.has(cartButton.dataset.cartItem);
    cartButton.hidden = false;
    cartButton.textContent = added ? 'Remove from cart' : 'Add to cart';
  }
  if (!cartList) return;
  cartList.replaceChildren();
  checkout.querySelectorAll('input[name=item]').forEach(input => input.remove());
  checkout.hidden = cart.size === 0;
  for (const [id, title] of cart) {
    const row = document.createElement('article');
    row.className = 'row';
    const content = document.createElement('div');
    const link = document.createElement('a');
    link.href = cartList.dataset.itemBase + id;
    link.textContent = title;
    content.append(link);
    const remove = document.createElement('button');
    remove.type = 'button';
    remove.className = 'secondary';
    remove.textContent = 'Remove';
    remove.setAttribute('aria-label', 'Remove ' + title + ' from cart');
    remove.addEventListener('click', () => {
      const next = new Map(cart);
      next.delete(id);
      if (saveCart(next)) {
        renderCart();
        cartList.querySelector('button, a')?.focus();
      }
    });
    row.append(content, remove);
    cartList.append(row);
    const input = document.createElement('input');
    input.type = 'hidden';
    input.name = 'item';
    input.value = id;
    checkout.append(input);
  }
  if (!cart.size) {
    const empty = document.createElement('p');
    empty.className = 'empty';
    const explore = document.createElement('a');
    explore.href = cartList.dataset.itemBase.replace(/\/$/, '') + '#marketplace';
    explore.textContent = 'Explore the marketplace';
    empty.append('Your cart is empty. ', explore);
    cartList.append(empty);
  }
}

const sentIds = document.querySelector('[data-cart-sent]')?.dataset.cartSent;
if (sentIds) {
  const next = new Map(cart);
  sentIds.split(',').forEach(id => next.delete(id));
  saveCart(next);
}
if (cartButton) {
  cartButton.addEventListener('click', () => {
    const next = new Map(cart);
    const id = cartButton.dataset.cartItem;
    const remove = next.delete(id);
    if (!remove && next.size >= 20) {
      cartStatus.textContent = 'Your cart can hold up to 20 listings.';
      return;
    }
    if (!remove) next.set(id, cartButton.dataset.itemTitle);
    if (saveCart(next)) {
      cartStatus.textContent = remove ? 'Removed from your cart.' : 'Added to your cart.';
      renderCart();
    }
  });
}
renderCart();
