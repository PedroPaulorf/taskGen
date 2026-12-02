package com.apptarefas.persistencia;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.TypeAdapter;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonWriter;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.function.Function;

/** Gson do app, com adaptadores para as datas do java.time. */
public final class Json {

    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");

    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .disableHtmlEscaping()
            .registerTypeAdapter(LocalDate.class, adaptador(LocalDate::toString, LocalDate::parse))
            .registerTypeAdapter(LocalTime.class, adaptador(t -> t.format(HH_MM), LocalTime::parse))
            .registerTypeAdapter(LocalDateTime.class, adaptador(LocalDateTime::toString, LocalDateTime::parse))
            .create();

    private Json() {
    }

    public static Gson gson() {
        return GSON;
    }

    /** TypeAdapter que grava o valor como texto (ex.: "2026-12-01", "14:30"). */
    private static <T> TypeAdapter<T> adaptador(Function<T, String> paraTexto, Function<String, T> deTexto) {
        return new TypeAdapter<T>() {
            @Override
            public void write(JsonWriter out, T valor) throws IOException {
                out.value(paraTexto.apply(valor));
            }

            @Override
            public T read(JsonReader in) throws IOException {
                return deTexto.apply(in.nextString());
            }
        }.nullSafe();
    }
}
