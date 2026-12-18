package com.careflow.repository;

import com.careflow.enums.Role;
import com.careflow.model.DoctorUser;
import com.careflow.model.User;
import com.careflow.patterns.factory.UserFactory;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonSerializationContext;
import com.google.gson.JsonSerializer;
import com.google.gson.TypeAdapter;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonWriter;

import java.io.IOException;
import java.lang.reflect.Type;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.function.Function;

/** Converts entities to and from JSON. Dates are stored as ISO-8601 text. */
public final class JsonCodec {

    private final Gson gson = new GsonBuilder()
            .setPrettyPrinting()
            .disableHtmlEscaping()
            .registerTypeAdapter(LocalDate.class, isoAdapter(LocalDate::parse))
            .registerTypeAdapter(LocalTime.class, isoAdapter(LocalTime::parse))
            .registerTypeAdapter(LocalDateTime.class, isoAdapter(LocalDateTime::parse))
            .registerTypeHierarchyAdapter(User.class, new UserAdapter())
            .create();

    public JsonElement toTree(Object entity, Class<?> type) {
        return gson.toJsonTree(entity, type);
    }

    public <T> T fromTree(JsonElement json, Class<T> type) {
        return gson.fromJson(json, type);
    }

    public String toText(JsonElement json) {
        return gson.toJson(json);
    }

    private static <T> TypeAdapter<T> isoAdapter(Function<String, T> parser) {
        return new TypeAdapter<T>() {
            @Override
            public void write(JsonWriter out, T value) throws IOException {
                out.value(value.toString());
            }

            @Override
            public T read(JsonReader in) throws IOException {
                return parser.apply(in.nextString());
            }
        }.nullSafe();
    }

    /**
     * Users are stored with their role so that the right subclass can be recreated on load
     * through the {@link UserFactory}.
     */
    private static final class UserAdapter implements JsonSerializer<User>, JsonDeserializer<User> {

        @Override
        public JsonElement serialize(User user, Type type, JsonSerializationContext context) {
            JsonObject json = new JsonObject();
            json.addProperty("id", user.getId());
            json.addProperty("role", user.getRole().name());
            json.addProperty("username", user.getUsername());
            json.addProperty("fullName", user.getFullName());
            json.addProperty("passwordHash", user.getPasswordHash());
            json.addProperty("passwordSalt", user.getPasswordSalt());
            json.addProperty("active", user.isActive());
            if (user instanceof DoctorUser doctor) {
                json.addProperty("doctorId", doctor.getDoctorId());
            }
            return json;
        }

        @Override
        public User deserialize(JsonElement json, Type type, JsonDeserializationContext context) {
            JsonObject obj = json.getAsJsonObject();
            try {
                Role role = Role.valueOf(obj.get("role").getAsString());
                User user = UserFactory.create(role, text(obj, "id"), text(obj, "username"),
                        text(obj, "fullName"), text(obj, "doctorId"));
                user.setPassword(text(obj, "passwordHash"), text(obj, "passwordSalt"));
                user.setActive(!obj.has("active") || obj.get("active").getAsBoolean());
                return user;
            } catch (RuntimeException e) {
                throw new JsonParseException("Invalid user record: " + e.getMessage(), e);
            }
        }
    }

    private static String text(JsonObject obj, String field) {
        JsonElement value = obj.get(field);
        return value == null || value.isJsonNull() ? null : value.getAsString();
    }
}
