package br.unirio.cloudpath.shared.web;

/** Expressões de validação de texto digitado. Caracteres de controle nunca são aceitos. */
public final class Texto {

    /** Ao menos um caractere visível, em uma única linha. */
    public static final String OBRIGATORIO = "(?U)(?=.*\\S)\\P{Cntrl}*";

    public static final String MENSAGEM_OBRIGATORIO = "deve ter ao menos um caractere visível, em uma única linha";

    public static final String UMA_LINHA = "(?U)\\P{Cntrl}*";

    public static final String MENSAGEM_UMA_LINHA = "deve ocupar uma única linha";

    /** Ao menos um caractere visível. Aceita quebra de linha e tabulação. */
    public static final String OBRIGATORIO_VARIAS_LINHAS = "(?U)(?=[\\s\\S]*\\S)[\\P{Cntrl}\\r\\n\\t]*";

    public static final String MENSAGEM_OBRIGATORIO_VARIAS_LINHAS =
            "deve ter ao menos um caractere visível, sem caracteres de controle";

    /** Aceita quebra de linha e tabulação. */
    public static final String VARIAS_LINHAS = "(?U)[\\P{Cntrl}\\r\\n\\t]*";

    public static final String MENSAGEM_VARIAS_LINHAS = "contém caracteres não permitidos";

    private Texto() {}
}
