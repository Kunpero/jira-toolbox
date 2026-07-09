package org.example.jiratoolbox.service.dto.bitbucket;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.List;

@Data
@Accessors(chain = true)
public class BitbucketPageResponse<T> {
    private Integer size;
    private Integer limit;
    private Boolean isLastPage;
    private Integer start;
    private Integer nextPageStart;
    private List<T> values;
}
