package com.synapsesai.marketdata.kraken;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = "kraken.websocket.auto-start=false")
class MarketDataKrakenServiceApplicationTests {

	@Test
	void contextLoads() {
	}

}
