package de.thws.adapters.in.api.dto;

import java.util.ArrayList;
import java.util.List;

public class InboxResponseDTO {

    public List<InboxItemDTO> items = new ArrayList<>();
    public List<Link> links = new ArrayList<>();

    public InboxResponseDTO() {}

    public InboxResponseDTO(List<InboxItemDTO> items) {
        if (items != null) this.items = items;
    }

    public InboxResponseDTO(List<InboxItemDTO> items, List<Link> links) {
        if (items != null) this.items = items;
        if (links != null) this.links = links;
    }
}
