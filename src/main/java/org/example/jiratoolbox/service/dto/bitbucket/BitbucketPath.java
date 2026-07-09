package org.example.jiratoolbox.service.dto.bitbucket;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.List;

@Data
@Accessors(chain = true)
public class BitbucketPath {
    private List<String> components;
    private String parent;
    private String name;
    private String extension;
    private String toString;
}
