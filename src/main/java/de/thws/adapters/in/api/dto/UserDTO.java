package de.thws.adapters.in.api.dto;


// createdAt nicht wirklich nötig, aber vielleicht irgendwann mal für Logging oder so

import java.util.ArrayList;
import java.util.List;

public class UserDTO {

    public List<Link> links = new ArrayList<>();
    public String id;
    public String createdAt;

    public UserDTO() {
    }

    public UserDTO(String id, String createdAt) {
        this.id = id;
        this.createdAt = createdAt;
    }
}
