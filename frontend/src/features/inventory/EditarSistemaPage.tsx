import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router';
import { Button } from '../../components/ui/Button';
import { PageHeader } from '../../components/ui/PageHeader';
import { temCodigo } from '../../lib/erros';
import { useAlterarSistema, type Sistema } from './api';
import { ConsultaSistema } from './ConsultaSistema';
import { FormularioSistema } from './FormularioSistema';

type Props = { sistema: Sistema; recarregar: () => Promise<Sistema | undefined> };

function Edicao({ sistema, recarregar }: Props) {
  // Fixa os dados de partida: uma atualização em segundo plano não pode apagar o que foi digitado.
  const [base, definirBase] = useState(sistema);
  const alterar = useAlterarSistema(sistema.id);
  const navegar = useNavigate();
  const detalhe = `/sistemas/${sistema.id}`;

  const usarDadosAtuais = async () => {
    const atual = await recarregar();
    if (!atual) return;
    alterar.reset();
    definirBase(atual);
  };

  return (
    <>
      <PageHeader
        titulo={`Editar ${base.nome}`}
        acima={
          <Link to={detalhe} className="text-primaria-forte underline">
            {base.nome}
          </Link>
        }
      />
      <FormularioSistema
        key={base.versao}
        inicial={base}
        rotuloEnviar="Salvar"
        voltarPara={detalhe}
        enviando={alterar.isPending}
        erro={alterar.error}
        acaoDoErro={
          temCodigo(alterar.error, 'CONFLITO_DE_VERSAO') && (
            <Button className="mt-2" onClick={() => void usarDadosAtuais()}>
              Descartar e carregar dados atuais
            </Button>
          )
        }
        aoEnviar={async (dados) => {
          await alterar.mutateAsync({ ...dados, versao: base.versao });
          await navegar(detalhe, { replace: true, state: { aviso: 'salvo' } });
        }}
      />
    </>
  );
}

export function EditarSistemaPage() {
  const { id = '' } = useParams();
  return (
    <ConsultaSistema id={id}>
      {(sistema, recarregar) => (
        <Edicao key={sistema.id} sistema={sistema} recarregar={recarregar} />
      )}
    </ConsultaSistema>
  );
}
