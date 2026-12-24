import { Link, Navigate, Outlet, useLocation, type RouteObject } from 'react-router';
import { EmptyState, ErrorState } from '../components/ui/Estados';
import { PageHeader } from '../components/ui/PageHeader';
import { Skeleton } from '../components/ui/Skeleton';
import { AvaliacaoPage } from '../features/assessment/AvaliacaoPage';
import { AvaliacoesPage } from '../features/assessment/AvaliacoesPage';
import { EditarModeloPage } from '../features/decisionmodel/EditarModeloPage';
import { ModeloPage } from '../features/decisionmodel/ModeloPage';
import { ModelosPage } from '../features/decisionmodel/ModelosPage';
import { NovoModeloPage } from '../features/decisionmodel/NovoModeloPage';
import { useSessao, useTemPerfil, type Perfil } from '../features/identity/api';
import { ContaPage } from '../features/identity/ContaPage';
import { DefinirSenhaPage } from '../features/identity/DefinirSenhaPage';
import { EditarUsuarioPage } from '../features/identity/EditarUsuarioPage';
import { LoginPage } from '../features/identity/LoginPage';
import { NovoUsuarioPage } from '../features/identity/NovoUsuarioPage';
import { RecuperarSenhaPage } from '../features/identity/RecuperarSenhaPage';
import { UsuarioPage } from '../features/identity/UsuarioPage';
import { UsuariosPage } from '../features/identity/UsuariosPage';
import { EditarSistemaPage } from '../features/inventory/EditarSistemaPage';
import { NovoSistemaPage } from '../features/inventory/NovoSistemaPage';
import { SistemaPage } from '../features/inventory/SistemaPage';
import { SistemasPage } from '../features/inventory/SistemasPage';
import { CompararPage } from '../features/review/CompararPage';
import { RelatorioPage } from '../features/review/RelatorioPage';
import { AppShell } from './AppShell';

function AreaAutenticada() {
  const sessao = useSessao();
  const local = useLocation();
  if (sessao.isPending) {
    return (
      <div className="mx-auto max-w-5xl p-8">
        <Skeleton rotulo="Carregando sessão" />
      </div>
    );
  }
  if (sessao.isError) {
    return (
      <main className="mx-auto max-w-xl p-8">
        <h1 className="sr-only">CloudPath indisponível</h1>
        <ErrorState
          titulo="Não foi possível verificar sua sessão"
          erro={sessao.error}
          aoTentarNovamente={() => void sessao.refetch()}
        />
      </main>
    );
  }
  if (!sessao.data) {
    return <Navigate to="/entrar" replace state={{ destino: local.pathname + local.search }} />;
  }
  return <AppShell sessao={sessao.data} />;
}

const CONSULTA: Perfil[] = ['ADMINISTRADOR', 'ANALISTA', 'GESTOR'];

function Inicio() {
  const consulta = useTemPerfil(...CONSULTA);
  return <Navigate to={consulta ? '/sistemas' : '/conta'} replace />;
}

function RequerPerfil({ perfis }: { perfis: Perfil[] }) {
  if (useTemPerfil(...perfis)) return <Outlet />;
  return (
    <>
      <PageHeader titulo="Acesso não permitido" />
      <EmptyState titulo="Seu perfil não permite acessar esta página">
        Se precisar deste acesso, fale com quem administra a sua organização.
      </EmptyState>
    </>
  );
}

function NaoEncontrada() {
  return (
    <>
      <PageHeader titulo="Página não encontrada" />
      <EmptyState titulo="O endereço não corresponde a nenhuma página">
        <Link to="/" className="text-primaria-forte underline">
          Ir para o início
        </Link>
      </EmptyState>
    </>
  );
}

function FalhaInesperada() {
  return (
    <main className="mx-auto max-w-xl p-8">
      <title>Erro · CloudPath</title>
      <h1 className="sr-only">Erro inesperado</h1>
      <ErrorState
        titulo="Esta página parou de funcionar"
        erro={null}
        aoTentarNovamente={() => window.location.reload()}
      />
    </main>
  );
}

export const rotas: RouteObject[] = [
  { path: '/entrar', element: <LoginPage />, errorElement: <FalhaInesperada /> },
  { path: '/recuperar-senha', element: <RecuperarSenhaPage />, errorElement: <FalhaInesperada /> },
  { path: '/definir-senha', element: <DefinirSenhaPage />, errorElement: <FalhaInesperada /> },
  {
    path: '/',
    element: <AreaAutenticada />,
    errorElement: <FalhaInesperada />,
    children: [
      { index: true, element: <Inicio /> },
      { path: 'conta', element: <ContaPage /> },
      {
        path: 'usuarios',
        element: <RequerPerfil perfis={['ADMINISTRADOR']} />,
        children: [
          { index: true, element: <UsuariosPage /> },
          { path: 'novo', element: <NovoUsuarioPage /> },
          { path: ':id', element: <UsuarioPage /> },
          { path: ':id/editar', element: <EditarUsuarioPage /> },
        ],
      },
      {
        path: 'sistemas',
        element: <RequerPerfil perfis={CONSULTA} />,
        children: [
          { index: true, element: <SistemasPage /> },
          { path: ':id', element: <SistemaPage /> },
          {
            element: <RequerPerfil perfis={['ANALISTA']} />,
            children: [
              { path: 'novo', element: <NovoSistemaPage /> },
              { path: ':id/editar', element: <EditarSistemaPage /> },
            ],
          },
        ],
      },
      {
        path: 'avaliacoes',
        element: <RequerPerfil perfis={CONSULTA} />,
        children: [
          { index: true, element: <AvaliacoesPage /> },
          { path: ':id', element: <AvaliacaoPage /> },
          { path: ':id/relatorio', element: <RelatorioPage /> },
          { path: ':id/comparar', element: <CompararPage /> },
        ],
      },
      {
        path: 'modelos',
        element: <RequerPerfil perfis={CONSULTA} />,
        children: [
          { index: true, element: <ModelosPage /> },
          { path: ':id', element: <ModeloPage /> },
          {
            element: <RequerPerfil perfis={['ADMINISTRADOR']} />,
            children: [
              { path: 'novo', element: <NovoModeloPage /> },
              { path: ':id/editar', element: <EditarModeloPage /> },
            ],
          },
        ],
      },
      { path: '*', element: <NaoEncontrada /> },
    ],
  },
];
