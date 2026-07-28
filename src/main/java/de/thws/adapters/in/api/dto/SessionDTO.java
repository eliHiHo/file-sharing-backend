package de.thws.adapters.in.api.dto;


import java.util.ArrayList;
import java.util.List;

public class SessionDTO {
    public List<Link> links = new ArrayList<>();
    public String id;
    public String token;      // <- neu
    public String createdAt;
    public String expiresAt;

    public SessionDTO() {
    }

    public SessionDTO(String id, String token, String createdAt, String expiresAt) {
        this.id = id;
        this.token = token;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
    }
}
