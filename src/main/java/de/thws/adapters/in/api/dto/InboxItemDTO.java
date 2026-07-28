package de.thws.adapters.in.api.dto;

import java.util.ArrayList;
import java.util.List;

public class InboxItemDTO {
    public List<Link> links = new ArrayList<>();
    public String id;
    public String filename;
    public String purpose;
    public String createdAt;  // ISO-8601 String
    public String expiresAt;  // ISO-8601 String
    public int viewLimit;
    public int viewCount;

    public InboxItemDTO() {
    }

    public InboxItemDTO(
            String id,
            String filename,
            String purpose,
            String createdAt,
            String expiresAt,
            int viewLimit,
            int viewCount
    ) {
        this.id = id;
        this.filename = filename;
        this.purpose = purpose;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
        this.viewLimit = viewLimit;
        this.viewCount = viewCount;
    }
}
