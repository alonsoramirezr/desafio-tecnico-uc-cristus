package cl.urgencia.infrastructure.web;

public class PeticionDemasiadoGrandeException extends RuntimeException {

    public PeticionDemasiadoGrandeException(int maximo) {
        super("la petición supera el máximo de " + maximo + " bytes");
    }
}
