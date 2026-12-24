import { zodResolver } from '@hookform/resolvers/zod';
import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { z } from 'zod';
import type { Coluna } from '../../components/ui/DataTable';
import { FormField } from '../../components/ui/FormField';
import { Textarea } from '../../components/ui/Textarea';
import { mostrarErrosNosCampos } from '../../lib/erros';
import { useSalvarTecnologia, useTecnologias, type DadosTecnologia, type Tecnologia } from './api';
import { DialogoItem } from './DialogoItem';
import { NaoInformado, TextoLongo } from './Elementos';
import { PainelItens } from './PainelItens';

const COLUNAS: Coluna<Tecnologia>[] = [
  { titulo: 'Nome', celula: (t) => <TextoLongo>{t.nome}</TextoLongo> },
  { titulo: 'Tipo', celula: (t) => <TextoLongo>{t.tipo}</TextoLongo> },
  { titulo: 'Versão', celula: (t) => t.versaoTecnologia ?? <NaoInformado /> },
  {
    titulo: 'Evidência',
    celula: (t) => <TextoLongo>{t.evidencia ?? <NaoInformado />}</TextoLongo>,
  },
];

const esquema = z.object({
  nome: z.string().trim().min(1, 'Informe o nome.').max(160, 'Use no máximo 160 caracteres.'),
  tipo: z.string().trim().min(1, 'Informe o tipo.').max(80, 'Use no máximo 80 caracteres.'),
  versaoTecnologia: z.string().max(60, 'Use no máximo 60 caracteres.'),
  evidencia: z.string().max(1000, 'Use no máximo 1.000 caracteres.'),
});

const valores = (t: Tecnologia | undefined): DadosTecnologia => ({
  nome: t?.nome ?? '',
  tipo: t?.tipo ?? '',
  versaoTecnologia: t?.versaoTecnologia ?? '',
  evidencia: t?.evidencia ?? '',
});

type PropsDialogo = {
  sistemaId: string;
  item: Tecnologia | undefined;
  recarregar: () => Promise<Tecnologia | undefined>;
  aoFechar: () => void;
  aoSalvar: () => void;
};

function DialogoTecnologia(p: PropsDialogo) {
  const [base, definirBase] = useState(p.item);
  const salvar = useSalvarTecnologia(p.sistemaId, base);
  const { register, handleSubmit, formState, setError, reset } = useForm<DadosTecnologia>({
    resolver: zodResolver(esquema),
    defaultValues: valores(base),
  });
  const erros = formState.errors;

  const recarregar = async () => {
    const atual = await p.recarregar();
    if (!atual) return p.aoFechar();
    salvar.reset();
    definirBase(atual);
    reset(valores(atual));
  };

  const enviar = handleSubmit(async (dados) => {
    try {
      await salvar.mutateAsync(dados);
      p.aoSalvar();
    } catch (erro) {
      mostrarErrosNosCampos(erro, ['nome', 'tipo', 'versaoTecnologia', 'evidencia'], setError);
    }
  });

  return (
    <DialogoItem
      titulo={base ? `Editar ${base.nome}` : 'Adicionar tecnologia'}
      enviando={salvar.isPending}
      erro={salvar.error}
      mensagemInexistente="Este registro não existe mais. Feche para ver a lista atual."
      aoRecarregar={() => void recarregar()}
      aoEnviar={(e) => void enviar(e)}
      aoFechar={p.aoFechar}
    >
      <FormField
        rotulo="Nome"
        autoComplete="off"
        erro={erros.nome?.message}
        {...register('nome')}
      />
      <div className="grid gap-5 sm:grid-cols-2">
        <FormField
          rotulo="Tipo"
          dica="Ex.: linguagem, banco de dados."
          autoComplete="off"
          erro={erros.tipo?.message}
          {...register('tipo')}
        />
        <FormField
          rotulo="Versão (opcional)"
          dica="Ex.: 8, 11g."
          autoComplete="off"
          erro={erros.versaoTecnologia?.message}
          {...register('versaoTecnologia')}
        />
      </div>
      <Textarea
        rotulo="Evidência (opcional)"
        dica="Documento, endereço ou parecer que confirma a informação. Não inclua senhas nem código-fonte."
        erro={erros.evidencia?.message}
        {...register('evidencia')}
      />
    </DialogoItem>
  );
}

export function PainelTecnologias({
  sistemaId,
  editavel,
}: {
  sistemaId: string;
  editavel: boolean;
}) {
  const [pagina, definirPagina] = useState(0);
  return (
    <PainelItens
      titulo="Tecnologias"
      descricao="Linguagens, bancos de dados e demais componentes em uso."
      vazio="Nenhuma tecnologia registrada."
      consulta={useTecnologias(sistemaId, pagina)}
      aoMudarPagina={definirPagina}
      colunas={COLUNAS}
      edicao={
        editavel
          ? {
              sistemaId,
              colecao: 'tecnologias',
              rotuloAdicionar: 'Adicionar tecnologia',
              nome: (t) => t.nome,
              formulario: (p) => <DialogoTecnologia sistemaId={sistemaId} {...p} />,
            }
          : undefined
      }
    />
  );
}
