package br.unirio.cloudpath.identity.infrastructure;

import br.unirio.cloudpath.identity.domain.TokenOpaco;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

/** Mensagens em texto simples. Os métodos informam se o servidor SMTP aceitou a mensagem. */
@Component
public class EmailsDeConta {

    private static final Logger LOG = LoggerFactory.getLogger(EmailsDeConta.class);

    private final JavaMailSender remetente;
    private final EmailProperties config;

    EmailsDeConta(JavaMailSender remetente, EmailProperties config) {
        this.remetente = remetente;
        this.config = config;
    }

    public boolean convite(String para, String organizacao, TokenOpaco token, Duration validade) {
        return enviar(para, "Seu acesso ao CloudPath", """
                Olá,

                Você foi cadastrado no CloudPath pela organização "%s".
                Para definir sua senha, abra o link abaixo. Ele vale por %s e só pode ser usado uma vez.

                %s

                Se você não esperava esta mensagem, ignore-a.
                """.formatted(organizacao, porExtenso(validade), link(token)));
    }

    public boolean redefinicao(String para, TokenOpaco token, Duration validade) {
        return enviar(para, "Redefinição de senha do CloudPath", """
                Olá,

                Recebemos um pedido para redefinir sua senha do CloudPath.
                Abra o link abaixo. Ele vale por %s e só pode ser usado uma vez.

                %s

                Se você não fez este pedido, ignore esta mensagem. Sua senha atual continua valendo.
                """.formatted(porExtenso(validade), link(token)));
    }

    public boolean senhaDefinida(String para) {
        return enviar(para, "Sua senha do CloudPath foi definida", """
                Olá,

                A senha da sua conta no CloudPath acabou de ser definida, e as sessões abertas foram encerradas.

                Se não foi você, redefina a senha em "Esqueci minha senha" e avise quem administra a sua organização.
                """);
    }

    public boolean senhaAlterada(String para) {
        return enviar(para, "Sua senha do CloudPath foi alterada", """
                Olá,

                A senha da sua conta no CloudPath acabou de ser alterada em "Minha conta". As outras sessões abertas
                foram encerradas.

                Se não foi você, redefina a senha em "Esqueci minha senha" e avise quem administra a sua organização.
                """);
    }

    public boolean enderecoAlterado(String enderecoAnterior) {
        return enviar(enderecoAnterior, "O e-mail da sua conta no CloudPath foi alterado", """
                Olá,

                Quem administra a sua organização trocou o e-mail da sua conta no CloudPath.
                Este endereço não serve mais para entrar nem para redefinir a senha.

                Se você não reconhece a alteração, avise quem administra a sua organização.
                """);
    }

    private String link(TokenOpaco token) {
        return UriComponentsBuilder.fromUri(config.urlPublica())
                .path("/definir-senha").fragment(token.valor()).build().toUriString();
    }

    private boolean enviar(String para, String assunto, String texto) {
        var mensagem = new SimpleMailMessage();
        mensagem.setFrom(config.remetente());
        mensagem.setTo(para);
        mensagem.setSubject(assunto);
        mensagem.setText(texto);
        try {
            remetente.send(mensagem);
            return true;
        } catch (MailException e) {
            // O texto da exceção pode conter o endereço; registra-se só o tipo.
            Throwable causa = e.getMostSpecificCause();
            LOG.error("Falha ao enviar e-mail: {} ({})",
                    e.getClass().getSimpleName(), causa == null ? "sem causa" : causa.getClass().getSimpleName());
            return false;
        }
    }

    private static String porExtenso(Duration d) {
        return d.toMinutes() % 60 == 0 && d.toHours() > 0
                ? d.toHours() + (d.toHours() == 1 ? " hora" : " horas")
                : d.toMinutes() + " minutos";
    }
}
