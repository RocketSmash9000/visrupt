package com.github.RocketSmash9000.visrupt;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.Files;

/**
 * Main entry point for the Visrupt video corruption tool
 */
public class Main {
	@SuppressWarnings("D")
    public static void main(String[] args) {
        if (args.length < 2) {
            printUsage();
            System.exit(1);
        }

        String inputFile = args[0];
        String outputFile = args[1];
        double corruptionProbability = 0.0001; // Default 0.01%
        Long seed = null;

        // Parse optional arguments
        for (int i = 2; i < args.length; i++) {
            if (args[i].equals("-p") || args[i].equals("--probability")) {
                if (i + 1 < args.length) {
                    try {
                        corruptionProbability = Double.parseDouble(args[++i]);
                    } catch (NumberFormatException e) {
                        System.err.println("Error: Invalid probability value");
                        System.exit(1);
                    }
                } else {
                    System.err.println("Error: Missing probability value");
                    System.exit(1);
                }
            } else if (args[i].equals("-s") || args[i].equals("--seed")) {
                if (i + 1 < args.length) {
                    try {
                        seed = Long.parseLong(args[++i]);
                    } catch (NumberFormatException e) {
                        System.err.println("Error: Invalid seed value");
                        System.exit(1);
                    }
                } else {
                    System.err.println("Error: Missing seed value");
                    System.exit(1);
                }
            }
        }

        Path inputPath = Paths.get(inputFile);
        Path outputPath = Paths.get(outputFile);

        // Validate input file
        if (!Files.exists(inputPath)) {
            System.err.println("Error: Input file does not exist: " + inputFile);
            System.exit(1);
        }

        if (!Files.isRegularFile(inputPath)) {
            System.err.println("Error: Input path is not a file: " + inputFile);
            System.exit(1);
        }

        // Check if output file already exists
        if (Files.exists(outputPath)) {
            System.err.println("Warning: Output file already exists and will be overwritten: " + outputFile);
        }

        // Validate file extension
        String fileName = inputFile.toLowerCase();
        if (!fileName.endsWith(".mp4") && !fileName.endsWith(".mkv") &&
            !fileName.endsWith(".avi") && !fileName.endsWith(".mov")) {
            System.err.println("Warning: File extension not recognized. Supported: .mp4, .mkv, .avi, .mov");
            System.err.println("Continuing anyway...");
        }

        try {
            VideoCorruptor corruptor;
            if (seed != null) {
                corruptor = new VideoCorruptor(corruptionProbability, seed);
            } else {
                corruptor = new VideoCorruptor(corruptionProbability);
            }

            long startTime = System.currentTimeMillis();
            corruptor.corruptVideo(inputPath, outputPath);
            long endTime = System.currentTimeMillis();

            System.out.println("\nTime elapsed: " + (endTime - startTime) / 1000.0 + " seconds");
            System.out.println("Corrupted file saved to: " + outputPath);

        } catch (Exception e) {
            System.err.println("Error during corruption: " + e.getMessage());
            e.printStackTrace();
            System.exit(1);
        }
    }

    private static void printUsage() {
        System.out.println("Visrupt - Video Corruption Tool");
        System.out.println("\nUsage: java -jar visrupt.jar <input_file> <output_file> [options]");
        System.out.println("\nArguments:");
        System.out.println("  input_file   Path to the video file to corrupt (mp4, mkv, avi, mov)");
        System.out.println("  output_file  Path where the corrupted video will be saved");
        System.out.println("\nOptions:");
        System.out.println("  -p, --probability <value>  Corruption probability (0.0 to 1.0, default: 0.1)");
        System.out.println("  -s, --seed <value>         Random seed for reproducible corruption");
        System.out.println("\nExamples:");
        System.out.println("  java -jar visrupt.jar input.mp4 output.mp4");
        System.out.println("  java -jar visrupt.jar video.mkv corrupted.mkv -p 0.05");
        System.out.println("  java -jar visrupt.jar movie.mp4 glitched.mp4 -p 0.15 -s 12345");
    }
}

