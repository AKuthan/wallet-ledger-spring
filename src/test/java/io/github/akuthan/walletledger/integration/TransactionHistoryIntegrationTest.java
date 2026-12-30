package io.github.akuthan.walletledger.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import io.github.akuthan.walletledger.domain.model.CurrencyCode;
import io.github.akuthan.walletledger.domain.model.Customer;
import io.github.akuthan.walletledger.domain.model.Wallet;
import io.github.akuthan.walletledger.integration.support.AbstractIntegrationTest;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

class TransactionHistoryIntegrationTest extends AbstractIntegrationTest {

  @Test
  void historyIsPagedNewestFirstWithACursor() throws Exception {
    Customer alice = fixtures.customer();
    Wallet wallet = fixtures.wallet(alice, CurrencyCode.EUR);
    for (int i = 1; i <= 5; i++) {
      fixtures.topUp(wallet, i + ".00");
    }
    String token = fixtures.tokenFor(alice);

    List<String> amounts = new ArrayList<>();
    String cursor = null;
    int pages = 0;
    do {
      MockHttpServletRequestBuilder request =
          get("/api/v1/wallets/{id}/transactions", wallet.id())
              .param("limit", "2")
              .header(HttpHeaders.AUTHORIZATION, token);
      if (cursor != null) {
        request.param("cursor", cursor);
      }
      JsonNode page =
          objectMapper.readTree(
              mvc.perform(request)
                  .andExpect(status().isOk())
                  .andReturn()
                  .getResponse()
                  .getContentAsString());
      page.get("items")
          .forEach(
              item -> {
                assertThat(item.get("type").asText()).isEqualTo("TOP_UP");
                assertThat(item.get("direction").asText()).isEqualTo("CREDIT");
                amounts.add(item.get("amount").decimalValue().toPlainString());
              });
      cursor = page.hasNonNull("nextCursor") ? page.get("nextCursor").asText() : null;
      pages++;
    } while (cursor != null);

    assertThat(pages).isEqualTo(3);
    assertThat(amounts).containsExactly("5.0", "4.0", "3.0", "2.0", "1.0");
  }

  @Test
  void aMalformedCursorIsABadRequest() throws Exception {
    Customer alice = fixtures.customer();
    Wallet wallet = fixtures.wallet(alice, CurrencyCode.EUR);

    mvc.perform(
            get("/api/v1/wallets/{id}/transactions", wallet.id())
                .param("cursor", "!!not-a-cursor!!")
                .header(HttpHeaders.AUTHORIZATION, fixtures.tokenFor(alice)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("invalid-cursor"));
  }
}
