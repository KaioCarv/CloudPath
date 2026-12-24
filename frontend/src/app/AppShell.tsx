import clsx from 'clsx';
import {
  CircleUser,
  ClipboardCheck,
  LogOut,
  Menu,
  Server,
  Users,
  Workflow,
  X,
  type LucideIcon,
} from 'lucide-react';
import { useEffect, useRef } from 'react';
import { NavLink, Outlet, useLocation } from 'react-router';
import { Logo } from '../components/Logo';
import { Alert } from '../components/ui/Alert';
import { Button } from '../components/ui/Button';
import { useSair, type Perfil, type Sessao } from '../features/identity/api';

type Item = { rotulo: string; para: string; Icone: LucideIcon; perfis?: Perfil[] };

/** Só entram itens que já existem. O backend continua sendo a autoridade sobre o acesso. */
const ITENS: Item[] = [
  {
    rotulo: 'Inventário',
    para: '/sistemas',
    Icone: Server,
    perfis: ['ADMINISTRADOR', 'ANALISTA', 'GESTOR'],
  },
  {
    rotulo: 'Avaliações',
    para: '/avaliacoes',
    Icone: ClipboardCheck,
    perfis: ['ADMINISTRADOR', 'ANALISTA', 'GESTOR'],
  },
  {
    rotulo: 'Modelos de decisão',
    para: '/modelos',
    Icone: Workflow,
    perfis: ['ADMINISTRADOR', 'ANALISTA', 'GESTOR'],
  },
  { rotulo: 'Usuários', para: '/usuarios', Icone: Users, perfis: ['ADMINISTRADOR'] },
  { rotulo: 'Minha conta', para: '/conta', Icone: CircleUser },
];

function Navegacao({ perfis }: { perfis: Perfil[] }) {
  return (
    <nav aria-label="Principal">
      <ul className="flex flex-col gap-1">
        {ITENS.filter((i) => !i.perfis || i.perfis.some((p) => perfis.includes(p))).map((i) => (
          <li key={i.para}>
            <NavLink
              to={i.para}
              className={({ isActive }) =>
                clsx(
                  'rounded-controle flex min-h-10 items-center gap-3 px-3 font-medium transition-colors',
                  isActive
                    ? 'bg-primaria-suave text-primaria-forte'
                    : 'text-texto-secundario hover:bg-fundo hover:text-texto',
                )
              }
            >
              <i.Icone className="size-5" aria-hidden="true" />
              {i.rotulo}
            </NavLink>
          </li>
        ))}
      </ul>
    </nav>
  );
}

export function AppShell({ sessao }: { sessao: Sessao }) {
  const sair = useSair();
  const { pathname } = useLocation();
  const menu = useRef<HTMLDialogElement>(null);
  const conteudo = useRef<HTMLElement>(null);
  const anterior = useRef(pathname);

  // Ao trocar de página, fecha o menu e leva o foco ao conteúdo novo.
  useEffect(() => {
    if (anterior.current === pathname) return;
    anterior.current = pathname;
    menu.current?.close();
    conteudo.current?.focus();
  }, [pathname]);

  return (
    <div className="min-h-dvh lg:grid lg:grid-cols-[15rem_1fr] print:block">
      <a
        href="#conteudo"
        className="bg-superficie text-primaria-forte rounded-controle shadow-flutuante sr-only z-10 px-4 py-2 focus:not-sr-only focus:absolute focus:m-2"
      >
        Ir para o conteúdo
      </a>
      <aside className="border-divisoria bg-superficie hidden border-r p-4 lg:block print:hidden">
        <div className="mb-6 px-1">
          <Logo />
        </div>
        <Navegacao perfis={sessao.perfis} />
      </aside>

      <dialog
        ref={menu}
        aria-label="Menu"
        className="bg-superficie shadow-flutuante m-0 h-dvh max-h-none w-72 max-w-[85vw] p-4"
      >
        <div className="mb-6 flex items-center justify-between">
          <Logo />
          <Button variante="sutil" aria-label="Fechar menu" onClick={() => menu.current?.close()}>
            <X className="size-5" aria-hidden="true" />
          </Button>
        </div>
        <Navegacao perfis={sessao.perfis} />
      </dialog>

      <div className="min-w-0">
        <header className="border-divisoria bg-superficie flex min-h-14 items-center gap-2 border-b px-4 lg:px-8 print:hidden">
          <Button
            variante="sutil"
            className="lg:hidden"
            aria-label="Abrir menu"
            onClick={() => menu.current?.showModal()}
          >
            <Menu className="size-5" aria-hidden="true" />
          </Button>
          <p className="min-w-0 flex-1 truncate font-medium">{sessao.organizacao.nome}</p>
          <span className="text-texto-secundario hidden truncate sm:block">{sessao.nome}</span>
          <Button variante="sutil" carregando={sair.isPending} onClick={() => sair.mutate()}>
            <LogOut className="size-4" aria-hidden="true" />
            Sair
          </Button>
        </header>
        <main
          ref={conteudo}
          id="conteudo"
          tabIndex={-1}
          className="mx-auto max-w-5xl px-4 py-6 lg:px-8"
        >
          {sair.isError && (
            <div className="mb-4">
              <Alert tom="erro">
                Não foi possível encerrar a sessão. Ela continua aberta. Tente novamente.
              </Alert>
            </div>
          )}
          <Outlet />
        </main>
      </div>
    </div>
  );
}
