import type { SyntheticEvent, ReactNode } from 'react';
import { Alert } from '../../components/ui/Alert';
import { Button } from '../../components/ui/Button';
import { Dialog } from '../../components/ui/Dialog';
import { mensagemDeErro, temCodigo } from '../../lib/erros';

type Props = {
  titulo: string;
  enviando: boolean;
  erro: Error | null;
  /** Mensagem para 404, que varia com o que pode ter deixado de existir. */
  mensagemInexistente: string;
  aoRecarregar: () => void;
  aoEnviar: (e: SyntheticEvent) => void;
  aoFechar: () => void;
  children: ReactNode;
};

/** Diálogo de inclusão ou edição de um item do sistema. */
export function DialogoItem(p: Props) {
  return (
    <Dialog titulo={p.titulo} aoFechar={p.aoFechar} className="w-[min(36rem,calc(100vw-2rem))]">
      <form noValidate className="flex flex-col gap-5" onSubmit={p.aoEnviar}>
        {p.erro && !temCodigo(p.erro, 'DADOS_INVALIDOS') && (
          <Alert tom="erro">
            <p>
              {temCodigo(p.erro, 'NAO_ENCONTRADO') ? p.mensagemInexistente : mensagemDeErro(p.erro)}
            </p>
            {temCodigo(p.erro, 'CONFLITO_DE_VERSAO') && (
              <Button className="mt-2" onClick={p.aoRecarregar}>
                Descartar e carregar dados atuais
              </Button>
            )}
          </Alert>
        )}
        {p.children}
        <div className="flex flex-wrap justify-end gap-2">
          <Button onClick={p.aoFechar}>Cancelar</Button>
          <Button type="submit" variante="primario" carregando={p.enviando}>
            Salvar
          </Button>
        </div>
      </form>
    </Dialog>
  );
}
