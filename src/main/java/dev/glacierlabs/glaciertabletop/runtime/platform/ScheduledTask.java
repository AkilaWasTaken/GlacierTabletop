package dev.glacierlabs.glaciertabletop.runtime.platform;

public interface ScheduledTask {
    ScheduledTask NONE = new ScheduledTask() {
        @Override
        public void cancel() {
        }

        @Override
        public boolean isCancelled() {
            return true;
        }
    };

    void cancel();

    boolean isCancelled();
}
