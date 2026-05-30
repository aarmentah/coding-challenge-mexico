package com.synapsesai.marketdata.coinbase.service;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentSkipListMap;

import org.springframework.stereotype.Service;

import com.synapsesai.marketdata.coinbase.dto.CoinbaseLevel2Event;
import com.synapsesai.marketdata.coinbase.dto.CoinbaseLevel2Update;

import lombok.extern.slf4j.Slf4j;

/**
 * Maintains an in-memory level2 order book and derives best bid/ask when ticker data
 * does not include those fields (e.g. {@code ticker_batch} channel).
 */
@Slf4j
@Service
public class CoinbaseLevel2Book {

    private final ConcurrentHashMap<String, ProductBook> books = new ConcurrentHashMap<>();

    /**
     * Applies a level2 snapshot or update for the configured product.
     */
    public void apply(CoinbaseLevel2Event event) {
        if (event.getProductId() == null || event.getUpdates() == null) {
            return;
        }

        ProductBook book = books.computeIfAbsent(event.getProductId(), ignored -> new ProductBook());
        for (CoinbaseLevel2Update update : event.getUpdates()) {
            book.applyUpdate(update);
        }
    }

    /**
     * Returns the current best bid and ask for the given product, if both sides are available.
     */
    public Optional<BestBidAsk> getBestBidAsk(String productId) {
        ProductBook book = books.get(productId);
        if (book == null) {
            return Optional.empty();
        }
        return book.bestBidAsk();
    }

    /**
     * Clears all tracked order books.
     */
    public void clear() {
        books.clear();
    }

    private static final class ProductBook {

        private final ConcurrentSkipListMap<BigDecimal, BigDecimal> bids =
                new ConcurrentSkipListMap<>(Comparator.reverseOrder());
        private final ConcurrentSkipListMap<BigDecimal, BigDecimal> asks =
                new ConcurrentSkipListMap<>();

        private void applyUpdate(CoinbaseLevel2Update update) {
            if (update.getPriceLevel() == null || update.getNewQuantity() == null) {
                return;
            }

            try {
                BigDecimal price = new BigDecimal(update.getPriceLevel());
                BigDecimal quantity = new BigDecimal(update.getNewQuantity());
                Map<BigDecimal, BigDecimal> side = "offer".equalsIgnoreCase(update.getSide())
                        || "ask".equalsIgnoreCase(update.getSide())
                        ? asks
                        : bids;

                if (quantity.compareTo(BigDecimal.ZERO) == 0) {
                    side.remove(price);
                } else {
                    side.put(price, quantity);
                }
            } catch (NumberFormatException exception) {
                log.debug("Ignoring invalid level2 update: {}", update, exception);
            }
        }

        private Optional<BestBidAsk> bestBidAsk() {
            Map.Entry<BigDecimal, BigDecimal> bestBid = bids.firstEntry();
            Map.Entry<BigDecimal, BigDecimal> bestAsk = asks.firstEntry();
            if (bestBid == null || bestAsk == null) {
                return Optional.empty();
            }
            return Optional.of(new BestBidAsk(
                    bestBid.getKey(),
                    bestBid.getValue(),
                    bestAsk.getKey(),
                    bestAsk.getValue()
            ));
        }
    }

    /**
     * Best bid/ask snapshot derived from the level2 book.
     */
    public record BestBidAsk(
            BigDecimal bidPrice,
            BigDecimal bidQty,
            BigDecimal askPrice,
            BigDecimal askQty
    ) {
    }
}
