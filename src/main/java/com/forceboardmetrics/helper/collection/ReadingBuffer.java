package com.forceboardmetrics.helper.collection;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * Thread-safe, bounded rolling buffer for timestamped readings. When full, oldest readings
 * are discarded. Used to hold readings temporarily before transmitting to clients.
 */
public final class ReadingBuffer {

    private final int capacity;
    private final TimestampedReading[] buffer;
    private int head;
    private int size;
    private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock();

    public ReadingBuffer(int capacity) {
        this.capacity = capacity;
        this.buffer = new TimestampedReading[capacity];
        this.head = 0;
        this.size = 0;
    }

    /**
     * Adds a reading to the buffer. If the buffer is full, the oldest reading is discarded.
     */
    public void add(TimestampedReading reading) {
        lock.writeLock().lock();
        try {
            buffer[head] = reading;
            head = (head + 1) % capacity;
            if (size < capacity) {
                size++;
            }
        } finally {
            lock.writeLock().unlock();
        }
    }

    /**
     * Returns all readings currently in the buffer in insertion order.
     */
    public List<TimestampedReading> drain() {
        lock.writeLock().lock();
        try {
            List<TimestampedReading> result = new ArrayList<>(size);
            if (size == 0) {
                return result;
            }
            int idx = (size < capacity) ? 0 : head;
            for (int i = 0; i < size; i++) {
                result.add(buffer[idx]);
                idx = (idx + 1) % capacity;
            }
            head = 0;
            size = 0;
            return result;
        } finally {
            lock.writeLock().unlock();
        }
    }

    /**
     * Returns the number of readings currently in the buffer without removing them.
     */
    public int size() {
        lock.readLock().lock();
        try {
            return size;
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Returns true if the buffer is empty.
     */
    public boolean isEmpty() {
        lock.readLock().lock();
        try {
            return size == 0;
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Returns the capacity of the buffer.
     */
    public int getCapacity() {
        return capacity;
    }
}
