package parchis.comandos;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInput;
import java.io.DataInputStream;
import java.io.DataOutput;
import java.io.DataOutputStream;
import java.io.IOException;

/**
 * Serializacion binaria simple de comandos con Data streams de Java puro
 * (AGENTS.md seccion 8). Lista para reutilizar en TCP en Fase 3.
 */
public final class SerializadorComandos {

    private static final byte TIPO_TIRAR = 1;
    private static final byte TIPO_MOVER = 2;
    private static final byte TIPO_PASAR = 3;
    private static final byte TIPO_SACAR = 4;
    private static final byte TIPO_DESHACER = 5;

    private SerializadorComandos() {
    }

    public static void escribir(ComandoAccion comando, DataOutput salida) throws IOException {
        if (comando == null || salida == null) {
            throw new IllegalArgumentException("Comando y salida son obligatorios");
        }
        if (comando instanceof AccionTirar) {
            salida.writeByte(TIPO_TIRAR);
            salida.writeInt(comando.getJugadorId());
        } else if (comando instanceof AccionMoverFicha) {
            AccionMoverFicha mover = (AccionMoverFicha) comando;
            salida.writeByte(TIPO_MOVER);
            salida.writeInt(mover.getJugadorId());
            salida.writeInt(mover.getFichaId());
            salida.writeInt(mover.getValorMovimiento());
            salida.writeInt(mover.getEntradaIds().size());
            for (Integer id : mover.getEntradaIds()) {
                salida.writeInt(id.intValue());
            }
        } else if (comando instanceof AccionDeshacer) {
            salida.writeByte(TIPO_DESHACER);
            salida.writeInt(comando.getJugadorId());
        } else if (comando instanceof AccionPasarTurno) {
            salida.writeByte(TIPO_PASAR);
            salida.writeInt(comando.getJugadorId());
        } else if (comando instanceof AccionSacarFicha) {
            AccionSacarFicha sacar = (AccionSacarFicha) comando;
            salida.writeByte(TIPO_SACAR);
            salida.writeInt(sacar.getJugadorId());
            salida.writeInt(sacar.getFichaId());
        } else {
            throw new IOException("Comando desconocido: " + comando.getClass().getName());
        }
    }

    public static ComandoAccion leer(DataInput entrada) throws IOException {
        if (entrada == null) {
            throw new IllegalArgumentException("La entrada es obligatoria");
        }
        byte tipo = entrada.readByte();
        switch (tipo) {
            case TIPO_TIRAR:
                return new AccionTirar(entrada.readInt());
            case TIPO_MOVER: {
                int jugadorId = entrada.readInt();
                int fichaId = entrada.readInt();
                int valor = entrada.readInt();
                int cantidadIds = entrada.readInt();
                java.util.List<Integer> ids = new java.util.ArrayList<Integer>();
                for (int i = 0; i < cantidadIds; i++) {
                    ids.add(Integer.valueOf(entrada.readInt()));
                }
                return new AccionMoverFicha(jugadorId, fichaId, valor, ids);
            }
            case TIPO_PASAR:
                return new AccionPasarTurno(entrada.readInt());
            case TIPO_SACAR:
                return new AccionSacarFicha(entrada.readInt(), entrada.readInt());
            case TIPO_DESHACER:
                return new AccionDeshacer(entrada.readInt());
            default:
                throw new IOException("Tipo de comando desconocido: " + tipo);
        }
    }

    public static byte[] aBytes(ComandoAccion comando) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream salida = new DataOutputStream(bytes);
        escribir(comando, salida);
        salida.flush();
        return bytes.toByteArray();
    }

    public static ComandoAccion desdeBytes(byte[] datos) throws IOException {
        if (datos == null) {
            throw new IllegalArgumentException("Los datos son obligatorios");
        }
        DataInputStream entrada = new DataInputStream(new ByteArrayInputStream(datos));
        return leer(entrada);
    }
}
