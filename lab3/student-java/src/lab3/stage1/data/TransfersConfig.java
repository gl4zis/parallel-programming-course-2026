package lab3.stage1.data;

public class TransfersConfig {
    private int transfers = 0;
    private final int maxTransfers;

    public TransfersConfig(int maxTransfers) {
        this.maxTransfers = maxTransfers;
    }

    public TransfersConfig inc() {
        var copy = new TransfersConfig(maxTransfers);
        copy.transfers = transfers + 1;
        return copy;
    }

    public boolean isValid() {
        return transfers <= maxTransfers;
    }

    public boolean isLast() {
        return transfers == maxTransfers;
    }
}
