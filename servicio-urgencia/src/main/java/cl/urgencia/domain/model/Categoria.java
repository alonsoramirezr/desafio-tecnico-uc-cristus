package cl.urgencia.domain.model;

/** Categoría de triage, de C1 (más grave) a C5 (menos grave). El orden de declaración es el de gravedad. */
public enum Categoria {
    C1,
    C2,
    C3,
    C4,
    C5;

    /** Convierte el número del triage, de 1 a 5, en su categoría. */
    public static Categoria desdeNumero(int numero) {
        return values()[numero - 1];
    }

    /** La categoría inmediatamente superior. C1 no tiene una. */
    public Categoria masGrave() {
        return values()[ordinal() - 1];
    }

    public int numero() {
        return ordinal() + 1;
    }
}
