package io.github.akuthan.walletledger.adapters.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

/**
 * @param nextCursor opaque cursor for the next page; absent on the last page
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record PageResponse<T>(List<T> items, String nextCursor) {}
