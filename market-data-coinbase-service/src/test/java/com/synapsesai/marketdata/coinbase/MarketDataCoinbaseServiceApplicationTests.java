package com.synapsesai.marketdata.coinbase;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = "coinbase.websocket.auto-start=false")
class MarketDataCoinbaseServiceApplicationTests {

	@Test
	void contextLoads() {
	}

}
