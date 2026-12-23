import '@testing-library/jest-dom/vitest';
import { cleanup } from '@testing-library/react';
import { afterEach } from 'vitest';

afterEach(() => {
  cleanup();
  document.cookie = 'XSRF-TOKEN=; Max-Age=0';
});

// O jsdom não implementa <dialog>. O comportamento real do menu é testado no Playwright.
HTMLDialogElement.prototype.close ??= function () {};
