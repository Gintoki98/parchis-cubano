package parchis.controlador;

import parchis.comandos.ComandoAccion;

/**
 * Punto unico de entrada de acciones. En Fase 2 lo implementa
 * {@link DespachadorLocal}; en Fase 3 un cliente podra enviar el comando por
 * TCP a traves de otra implementacion.
 */
public interface DespachadorComandos {
    ResultadoComando despachar(ComandoAccion comando);
}
