package org.example.jiratoolbox.service.dto.changelog;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDateTime;
import java.util.List;

/**
 * DTO representing a single changelog history entry
 */
public class ChangelogHistory {
    
    @JsonProperty("id")
    private String id;
    
    @JsonProperty("author")
    private ChangelogAuthor author;
    
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss.SSSZ")
    private LocalDateTime created;
    
    @JsonProperty("items")
    private List<ChangelogItem> items;
    
    // Default constructor
    public ChangelogHistory() {}
    
    // Constructor with required fields
    public ChangelogHistory(String id, ChangelogAuthor author, LocalDateTime created, List<ChangelogItem> items) {
        this.id = id;
        this.author = author;
        this.created = created;
        this.items = items;
    }
    
    // Getters and Setters
    public String getId() {
        return id;
    }
    
    public void setId(String id) {
        this.id = id;
    }
    
    public ChangelogAuthor getAuthor() {
        return author;
    }
    
    public void setAuthor(ChangelogAuthor author) {
        this.author = author;
    }
    
    public LocalDateTime getCreated() {
        return created;
    }
    
    public void setCreated(LocalDateTime created) {
        this.created = created;
    }
    
    public List<ChangelogItem> getItems() {
        return items;
    }
    
    public void setItems(List<ChangelogItem> items) {
        this.items = items;
    }
    

    
    @Override
    public String toString() {
        return "ChangelogHistory{" +
                "id='" + id + '\'' +
                ", author=" + author +
                ", created='" + created + '\'' +
                ", items=" + items +
                '}';
    }
}
