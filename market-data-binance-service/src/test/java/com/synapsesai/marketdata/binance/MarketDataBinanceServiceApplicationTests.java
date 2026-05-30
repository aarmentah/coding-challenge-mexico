package com.synapsesai.marketdata.binance;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = "binance.websocket.auto-start=false")
class MarketDataBinanceServiceApplicationTests {

	@Test
	void contextLoads() {
	}

}
