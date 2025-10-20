package com.github.RocketSmash9000.visrupt;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * A tool to corrupt video files while maintaining playability.
 * Corrupts video frame data with a specified probability while preserving
 * file structure, headers, and audio streams.
 */
public class VideoCorruptor {

    private final Random random;
    private final double corruptionProbability;
    private static final int CHUNK_SIZE = 16384;

	/**
     * Creates a VideoCorruptor with specified corruption probability
     * @param corruptionProbability Probability (0.0 to 1.0) that each byte will be corrupted
     */
    public VideoCorruptor(double corruptionProbability) {
        this(corruptionProbability, System.currentTimeMillis());
    }

    /**
     * Creates a VideoCorruptor with specified corruption probability and seed
     * @param corruptionProbability Probability (0.0 to 1.0) that each byte will be corrupted
     * @param seed Random seed for reproducible corruption
     */
    public VideoCorruptor(double corruptionProbability, long seed) {
        if (corruptionProbability < 0.0 || corruptionProbability > 1.0) {
            throw new IllegalArgumentException("Corruption probability must be between 0.0 and 1.0");
        }
        this.corruptionProbability = corruptionProbability;
        this.random = new Random(seed);
    }

    /**
     * Corrupts a video file and writes the result to a new file
     * @param inputPath Path to the input video file
     * @param outputPath Path where the corrupted video will be written
     * @throws IOException If an I/O error occurs
     */
    public void corruptVideo(Path inputPath, Path outputPath) throws IOException {
        long fileSize = Files.size(inputPath);

        System.out.println("Starting video corruption...");
        System.out.println("Input: " + inputPath);
        System.out.println("Output: " + outputPath);
        System.out.println("File size: " + formatBytes(fileSize));
        System.out.println("Corruption probability: " + (corruptionProbability * 100) + "%");

        String fileName = inputPath.getFileName().toString().toLowerCase();

        if (fileName.endsWith(".mp4") || fileName.endsWith(".mov") || fileName.endsWith(".m4v")) {
            corruptMP4(inputPath, outputPath, fileSize);
        } else if (fileName.endsWith(".mkv") || fileName.endsWith(".webm")) {
            corruptMKV(inputPath, outputPath, fileSize);
        } else {
            // Fallback to simple corruption for unknown formats
            corruptGeneric(inputPath, outputPath, fileSize);
        }
    }

    /**
     * Corrupts an MP4 file by parsing its box structure and only corrupting mdat content
     */
    private void corruptMP4(Path inputPath, Path outputPath, long fileSize) throws IOException {
        long bytesCorrupted = 0;
        long totalCorruptibleBytes = 0;

        try (RandomAccessFile input = new RandomAccessFile(inputPath.toFile(), "r");
             OutputStream output = new BufferedOutputStream(Files.newOutputStream(outputPath))) {

            System.out.println("Parsing MP4 structure...");
            List<MP4Box> boxes = parseMP4Boxes(input, fileSize);

            System.out.println("Found " + boxes.size() + " top-level boxes");

            long position = 0;
            for (MP4Box box : boxes) {
                input.seek(position);

                // Read box header (size + type)
                byte[] header = new byte[8];
                input.readFully(header);
                output.write(header);

                long boxContentSize = box.size - 8;

                // If this is mdat (media data), corrupt it selectively
                if (box.type.equals("mdat")) {
                    System.out.println("Processing mdat box (" + formatBytes(boxContentSize) + ")...");
                    bytesCorrupted += corruptMdatContent(input, output, boxContentSize);
                    totalCorruptibleBytes += boxContentSize;
                } else {
                    // Copy other boxes unchanged
                    copyBytes(input, output, boxContentSize);
                }

                position += box.size;

                // Progress indicator
                double progress = (double) position / fileSize * 100;
                System.out.printf("Progress: %.1f%%\r", progress);
            }
        }

        System.out.println("\nCorruption complete!");
        System.out.println("Bytes corrupted: " + formatBytes(bytesCorrupted));
        if (totalCorruptibleBytes > 0) {
            System.out.println("Corruption rate: " + String.format("%.2f%%",
                (double) bytesCorrupted / totalCorruptibleBytes * 100));
        }
    }

    /**
     * Corrupts the content of an mdat box more intelligently
     */
    private long corruptMdatContent(RandomAccessFile input, OutputStream output, long size) throws IOException {
        long bytesCorrupted = 0;
        long remaining = size;
        byte[] buffer = new byte[CHUNK_SIZE];

        // Skip the first 1KB of mdat to avoid corrupting critical NAL unit headers
        long skipSize = Math.min(1024, size / 10);
        if (skipSize > 0) {
            copyBytes(input, output, skipSize);
            remaining -= skipSize;
        }

        // Corrupt the middle portion in chunks
        while (remaining > 0) {
            int toRead = (int) Math.min(buffer.length, remaining);
            int bytesRead = input.read(buffer, 0, toRead);

            if (bytesRead == -1) break;

            // Apply corruption with intermittent safe zones
            byte[] corruptedBuffer = corruptVideoChunk(buffer, bytesRead);

            // Count corrupted bytes
            for (int i = 0; i < bytesRead; i++) {
                if (buffer[i] != corruptedBuffer[i]) {
                    bytesCorrupted++;
                }
            }

            output.write(corruptedBuffer, 0, bytesRead);
            remaining -= bytesRead;
        }

        return bytesCorrupted;
    }

    /**
     * Corrupts a video chunk while preserving NAL unit boundaries
     */
	@SuppressWarnings("D")
    private byte[] corruptVideoChunk(byte[] buffer, int length) {
        byte[] result = new byte[length];
        System.arraycopy(buffer, 0, result, 0, length);

        for (int i = 0; i < length; i++) {
            // Look for NAL unit start codes (00 00 00 01 or 00 00 01)
            boolean isNALBoundary = false;

            if (i >= 3 && buffer[i-3] == 0 && buffer[i-2] == 0 && buffer[i-1] == 0 && buffer[i] == 1) {
                isNALBoundary = true;
            } else if (i >= 2 && buffer[i-2] == 0 && buffer[i-1] == 0 && buffer[i] == 1) {
                isNALBoundary = true;
            }

            // Skip NAL headers and the next 4 bytes after start codes
            if (isNALBoundary || (i > 0 && i < 5 &&
                ((i >= 4 && buffer[i-4] == 0 && buffer[i-3] == 0 && buffer[i-2] == 0 && buffer[i-1] == 1) ||
                 (i >= 3 && buffer[i-3] == 0 && buffer[i-2] == 0 && buffer[i-1] == 1)))) {
                continue;
            }

            // Corrupt with probability
            if (random.nextDouble() < corruptionProbability) {
                result[i] = corruptByteGently(result[i]);
            }
        }

        return result;
    }


    /**
     * Corrupts MKV files (simpler approach for now)
     */
    private void corruptMKV(Path inputPath, Path outputPath, long fileSize) throws IOException {
        corruptGeneric(inputPath, outputPath, fileSize);
    }

    /**
     * Generic corruption for unknown formats - very conservative
     */
    private void corruptGeneric(Path inputPath, Path outputPath, long fileSize) throws IOException {
        long bytesCorrupted = 0;

        // For unknown formats, preserve more of the file
        long safeHeader = Math.min(fileSize / 10, 50000); // First 10% or 50KB
        long safeFooter = Math.min(fileSize / 20, 10000); // Last 5% or 10KB

        try (InputStream input = new BufferedInputStream(Files.newInputStream(inputPath));
             OutputStream output = new BufferedOutputStream(Files.newOutputStream(outputPath))) {

            byte[] buffer = new byte[CHUNK_SIZE];
            int bytesRead;
            long position = 0;

            while ((bytesRead = input.read(buffer)) != -1) {
                boolean inSafeZone = position < safeHeader ||
                                    position + bytesRead > fileSize - safeFooter;

                if (inSafeZone) {
                    output.write(buffer, 0, bytesRead);
                } else {
                    byte[] corruptedBuffer = corruptVideoChunk(buffer, bytesRead);

                    for (int i = 0; i < bytesRead; i++) {
                        if (buffer[i] != corruptedBuffer[i]) {
                            bytesCorrupted++;
                        }
                    }

                    output.write(corruptedBuffer, 0, bytesRead);
                }

                position += bytesRead;

                if (bytesRead % (1024 * 1024) == 0) {
                    double progress = (double) position / fileSize * 100;
                    System.out.printf("Progress: %.1f%%\r", progress);
                }
            }
        }

        System.out.println("\nCorruption complete!");
        System.out.println("Bytes corrupted: " + formatBytes(bytesCorrupted));
    }

    /**
     * Parse MP4 box structure
     */
    private List<MP4Box> parseMP4Boxes(RandomAccessFile file, long fileSize) throws IOException {
        List<MP4Box> boxes = new ArrayList<>();
        long position = 0;

        while (position < fileSize) {
            file.seek(position);

            if (fileSize - position < 8) break;

            long boxSize = readUInt32(file);
            String boxType = readString(file);

            if (boxSize == 1) {
                // Extended size
                boxSize = readUInt64(file);
            } else if (boxSize == 0) {
                // Box extends to end of file
                boxSize = fileSize - position;
            }

            boxes.add(new MP4Box(boxType, boxSize, position));
            position += boxSize;
        }

        return boxes;
    }

    private long readUInt32(RandomAccessFile file) throws IOException {
        byte[] bytes = new byte[4];
        file.readFully(bytes);
        return ((bytes[0] & 0xFFL) << 24) | ((bytes[1] & 0xFFL) << 16) |
               ((bytes[2] & 0xFFL) << 8) | (bytes[3] & 0xFFL);
    }

    private long readUInt64(RandomAccessFile file) throws IOException {
        byte[] bytes = new byte[8];
        file.readFully(bytes);
        long result = 0;
        for (int i = 0; i < 8; i++) {
            result = (result << 8) | (bytes[i] & 0xFFL);
        }
        return result;
    }

    private String readString(RandomAccessFile file) throws IOException {
        byte[] bytes = new byte[4];
        file.readFully(bytes);
        return new String(bytes);
    }

    private void copyBytes(RandomAccessFile input, OutputStream output, long size) throws IOException {
        byte[] buffer = new byte[CHUNK_SIZE];
        long remaining = size;

        while (remaining > 0) {
            int toRead = (int) Math.min(buffer.length, remaining);
            int bytesRead = input.read(buffer, 0, toRead);
            if (bytesRead == -1) break;
            output.write(buffer, 0, bytesRead);
            remaining -= bytesRead;
        }
    }

    /**
     * Corrupts a single byte using GENTLE corruption techniques
     * This creates subtle glitches rather than complete destruction
     */
    private byte corruptByteGently(byte original) {
        int technique = random.nextInt(10);

        return switch (technique) {
            case 0, 1, 2 -> { // Single bit flip (most common - 30%)
                // Only flip lower bits which have less dramatic effect
                int bitPosition = random.nextInt(4); // Only flip bits 0-3
                yield (byte) (original ^ (1 << bitPosition));
            }
            case 3, 4 -> { // Very small noise (20%)
                int noise = random.nextInt(9) - 4; // -4 to +4
                yield (byte) (original + noise);
            }
            case 5, 6 -> // Shift by 1 bit only (20%)
	            random.nextBoolean() ? (byte) (original << 1) : (byte) (original >>> 1);
            case 7 -> { // Swap nibbles (10%)
                int high = (original & 0xF0) >>> 4;
                int low = (original & 0x0F);
                yield (byte) ((low << 4) | high);
            }
            case 8 -> // XOR with small value (10%)
	            (byte) (original ^ random.nextInt(16));
            case 9 -> // Increment/decrement (10%)
	            random.nextBoolean() ? (byte) (original + 1) : (byte) (original - 1);
            default -> original;
        };
    }

    /**
     * @deprecated
     * Legacy aggressive corruption method - not used for video corruption.
     * Can be used for a more aggressive approach, and will yield more corrupted results.
     */
    private byte corruptByte(byte original) {
        int technique = random.nextInt(5);

        return switch (technique) {
            case 0 -> { // Bit flip
                int bitPosition = random.nextInt(8);
                yield (byte) (original ^ (1 << bitPosition));
            }
            case 1 -> (byte) random.nextInt(256); // Random value
            case 2 -> (byte) (original << random.nextInt(4)); // Shift bits
            case 3 -> (byte) ~original; // Invert
            case 4 -> (byte) (original + random.nextInt(51) - 25); // Add noise
            default -> original;
        };
    }

    private String formatBytes(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format("%.2f KB", bytes / 1024.0);
        if (bytes < 1024 * 1024 * 1024) return String.format("%.2f MB", bytes / (1024.0 * 1024));
        return String.format("%.2f GB", bytes / (1024.0 * 1024 * 1024));
    }

	/**
     * Represents an MP4 box/atom
     */
    private static class MP4Box {
        String type;
        long size;
        long position;

        MP4Box(String type, long size, long position) {
            this.type = type;
            this.size = size;
            this.position = position;
        }
    }
}

