import './app/csp';
import { QueryClientProvider } from '@tanstack/react-query';
import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { createBrowserRouter } from 'react-router';
import { RouterProvider } from 'react-router/dom';
import { criarCliente } from './app/cliente';
import { rotas } from './app/rotas';
import './styles/tokens.css';

const raiz = document.getElementById('raiz');
if (!raiz) throw new Error('Elemento raiz ausente');

createRoot(raiz).render(
  <StrictMode>
    <QueryClientProvider client={criarCliente()}>
      <RouterProvider router={createBrowserRouter(rotas)} />
    </QueryClientProvider>
  </StrictMode>,
);
