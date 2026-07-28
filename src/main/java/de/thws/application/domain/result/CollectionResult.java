package de.thws.application.domain.result;

import java.util.Collections;
import java.util.List;

public class CollectionResult<T> extends Result {

    private List<T> items;

    // Paging optional (mby später erweitern)
    private Integer page;
    private Integer size;
    private Long totalItems;

    public CollectionResult() {
        super();
        this.items = Collections.emptyList();
    }

    public CollectionResult(List<T> items) {
        super();
        this.items = (items == null) ? Collections.emptyList() : List.copyOf(items);
    }

    public List<T> getItems() {
        return items;
    }

    public void setItems(List<T> items) {
        this.items = (items == null) ? Collections.emptyList() : List.copyOf(items);
    }

    public Integer getPage() {
        return page;
    }

    public void setPage(Integer page) {
        this.page = page;
    }

    public Integer getSize() {
        return size;
    }

    public void setSize(Integer size) {
        this.size = size;
    }

    public Long getTotalItems() {
        return totalItems;
    }

    public void setTotalItems(Long totalItems) {
        this.totalItems = totalItems;
    }

    @Override
    public boolean isEmpty() {
        return items == null || items.isEmpty();
    }
}
