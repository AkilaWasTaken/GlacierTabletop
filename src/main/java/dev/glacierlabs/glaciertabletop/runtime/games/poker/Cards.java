package dev.glacierlabs.glaciertabletop.runtime.games.poker;

public final class Cards {
    public static final String[] RANKS = {"2", "3", "4", "5", "6", "7", "8", "9", "10", "J", "Q", "K", "A"};
    public static final String[] SUITS = {"♠", "♥", "♦", "♣"};
    public static final String[] CATEGORIES = {"high-card", "pair", "two-pair", "three-kind", "straight", "flush",
            "full-house", "four-kind", "straight-flush"};

    private Cards() {
    }

    public static int rank(int card) {
        return card / 4;
    }

    public static int suit(int card) {
        return card % 4;
    }

    public static boolean red(int card) {
        return suit(card) == 1 || suit(card) == 2;
    }

    public static String label(int card) {
        return RANKS[rank(card)] + SUITS[suit(card)];
    }

    public static int category(int score) {
        return score >>> 20;
    }

    public static int best(int[] cards) {
        int best = -1;
        int n = cards.length;
        int[] five = new int[5];
        for (int a = 0; a < n; a++) {
            for (int b = a + 1; b < n; b++) {
                for (int c = b + 1; c < n; c++) {
                    for (int d = c + 1; d < n; d++) {
                        for (int e = d + 1; e < n; e++) {
                            five[0] = cards[a];
                            five[1] = cards[b];
                            five[2] = cards[c];
                            five[3] = cards[d];
                            five[4] = cards[e];
                            best = Math.max(best, five(five));
                        }
                    }
                }
            }
        }
        return best;
    }

    public static int five(int[] cards) {
        int[] counts = new int[13];
        boolean flush = true;
        for (int i = 0; i < 5; i++) {
            counts[rank(cards[i])]++;
            if (suit(cards[i]) != suit(cards[0])) {
                flush = false;
            }
        }
        int straightHigh = straightHigh(counts);
        int[] order = new int[5];
        int filled = 0;
        for (int want = 4; want >= 1; want--) {
            for (int r = 12; r >= 0; r--) {
                if (counts[r] == want) {
                    for (int k = 0; k < want; k++) {
                        order[filled++] = r;
                    }
                }
            }
        }
        int kicker = 0;
        for (int r : order) {
            kicker = (kicker << 4) | r;
        }
        if (straightHigh >= 0) {
            return (flush ? 8 : 4) << 20 | straightHigh;
        }
        return category(order, flush) << 20 | kicker;
    }

    private static int straightHigh(int[] counts) {
        int run = counts[12] == 1 ? 1 : 0;
        int high = -1;
        for (int rank = 0; rank < 13; rank++) {
            run = counts[rank] == 1 ? run + 1 : 0;
            if (run >= 5) {
                high = rank;
            }
        }
        return high;
    }

    private static int category(int[] order, boolean flush) {
        if (order[0] == order[3]) {
            return 7;
        }
        if (order[0] == order[2]) {
            return order[3] == order[4] ? 6 : 3;
        }
        if (flush) {
            return 5;
        }
        if (order[0] == order[1]) {
            return order[2] == order[3] ? 2 : 1;
        }
        return 0;
    }
}
