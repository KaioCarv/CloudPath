import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router';
import { BotaoVoltar } from '../../components/ui/BotaoVoltar';
import { Button } from '../../components/ui/Button';
import { EmptyState } from '../../components/ui/Estados';
import { PageHeader } from '../../components/ui/PageHeader';
import { temCodigo } from '../../lib/erros';
import { useAlterarModelo, type Modelo } from './api';
import { ConsultaModelo } from './ConsultaModelo';
import { FormularioModelo } from './FormularioModelo';

type Props = { modelo: Modelo; recarregar: () => Promise<Modelo | undefined> };

function Edicao({ modelo, recarregar }: Props) {
  // Fixa os dados de partida: uma atualização em segundo plano não pode apagar o que foi digitado.
  const [base, definirBase] = useState(modelo);
  const alterar = useAlterarModelo(modelo.id);
  const navegar = useNavigate();
  const detalhe = `/modelos/${modelo.id}`;

  const usarDadosAtuais = async () => {
    const atual = await recarregar();
    if (!atual) return;
    alterar.reset();
    definirBase(atual);
  };

  return (
    <>
      <PageHeader
        titulo={`Editar ${base.identificador}`}
        descricao="O rascunho pode ser salvo incompleto. A árvore é verificada ao validar e ao publicar."
        acima={<BotaoVoltar para={`/modelos/${base.id}`} destino={base.identificador} />}
      />
      {base.status === 'PUBLICADO' ? (
        <EmptyState titulo="Modelo publicado não pode ser alterado">
          <Link to={`/modelos/novo?base=${base.id}`} className="text-primaria-forte underline">
            Criar versão a partir desta
          </Link>
        </EmptyState>
      ) : (
        <FormularioModelo
          key={base.versao}
          inicial={base}
          voltarPara={detalhe}
          enviando={alterar.isPending}
          erro={alterar.error}
          acaoDoErro={
            (temCodigo(alterar.error, 'CONFLITO_DE_VERSAO') ||
              temCodigo(alterar.error, 'MODELO_PUBLICADO')) && (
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
      )}
    </>
  );
}

export function EditarModeloPage() {
  const { id = '' } = useParams();
  return (
    <ConsultaModelo id={id}>
      {(modelo, recarregar) => <Edicao key={modelo.id} modelo={modelo} recarregar={recarregar} />}
    </ConsultaModelo>
  );
}
