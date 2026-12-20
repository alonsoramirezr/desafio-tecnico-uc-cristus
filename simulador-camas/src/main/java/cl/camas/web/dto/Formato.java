package cl.camas.web.dto;

/** Los códigos y claves solo tienen letras, números y guiones, y a lo más 50 caracteres (plan.md, H2). */
public final class Formato {

    public static final String CODIGO = "[A-Za-z0-9-]{1,50}";

    private Formato() {}
}
