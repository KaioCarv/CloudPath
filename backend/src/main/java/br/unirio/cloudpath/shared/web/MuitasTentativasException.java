package br.unirio.cloudpath.shared.web;

public class MuitasTentativasException extends ApiException {

    private final long segundosDeEspera;

    public MuitasTentativasException(long segundosDeEspera) {
        super(CodigoErro.MUITAS_TENTATIVAS);
        this.segundosDeEspera = segundosDeEspera;
    }

    public long segundosDeEspera() {
        return segundosDeEspera;
    }
}
