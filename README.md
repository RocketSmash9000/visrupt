# Visrupt - Video Corruption Tool
A Java tool that corrupts video files (MP4, MKV, AVI, MOV) while maintaining playability. The tool selectively corrupts video frame data using probability-based corruption while preserving critical file structures, headers, and audio streams.

## Features
- **Probability-based corruption**: Each byte has a configurable chance of being corrupted
- **Maintains playability**: Preserves file headers, metadata, and critical structures (hopefully)
- **Audio preservation**: Audio streams remain unaffected
- **Multiple corruption techniques**: Bit flipping, randomization, bit shifting, inversion, and noise addition
- **Progress tracking**: Real-time progress display during corruption
- **Reproducible results**: Optional seed parameter for consistent corruption patterns
- **Format switching**: Output can be saved in a different container format if desired (tested with MKV to MP4)

## How It Works
The tool works by:
1. Reading the original video file in chunks
2. Preserving critical file structure (headers, footers, codec signatures)
3. Applying random corruption to video frame data based on probability
4. Skipping areas near audio codec identifiers and critical metadata
5. Writing the corrupted data to a new file

This approach ensures that:
- The file structure remains valid
- The video player can still parse and play the file
- Audio remains intact
- Visual glitches appear throughout the video while maintaining some resemblance to the original

## Building the Project
Requirements:
- Java 21 or higher
- Maven

```bash
mvn clean package
```

This will create `visrupt.jar` in the `target` directory.

## Usage
### Basic Usage
```bash
java -jar target/visrupt.jar input.mp4 output.mp4
```

This will corrupt the input video with a default 0.01% corruption probability.

### With Custom Corruption Probability
```bash
java -jar target/visrupt.jar input.mkv output.mkv -p 0.00001
```

Use `-p` or `--probability` to set corruption probability (0.0 to 1.0):
- `0.00001` = 0.001% - Light corruption, noticeable corruption
- `0.0001` = 0.01% - Corrupted video, still somewhat watchable (**default**)
- `0.001` = 0.1% - Moderate corruption, doesn't maintain original video structure
- `0.01` = 1% - Heavy corruption, almost zero resemblance to original
- Anything past `0.1` might be completely unwatchable due to excessive corruption.

### With Reproducible Seed
```bash
java -jar target/visrupt.jar video.mp4 glitched.mp4 -p 0.15 -s 12345
```

Use `-s` or `--seed` to set a random seed for reproducible corruption patterns.

## Examples
```bash
# Light corruption (0.001%)
java -jar target/visrupt.jar movie.mp4 movie_corrupted.mp4 -p 0.00001

# Heavy corruption (1%)
java -jar target/visrupt.jar video.mkv video_glitched.mkv -p 0.01

# Reproducible corruption
java -jar target/visrupt.jar input.mp4 output.mp4 -p 0.1 -s 42
```

## Supported Formats
- MP4 (`.mp4`)
- MKV (`.mkv`)
- AVI (`.avi`)
- MOV (`.mov`)

Other container formats may work but are not officially tested.

It is possible to change the output format by specifying a different file extension for the output file (e.g., input.mkv to output.mp4), but results may vary.

## Output Example
```
Starting video corruption...
Input: input.mp4
Output: output.mp4
File size: 45.67 MB
Corruption probability: 1.0%
Progress: 100.0%

Corruption complete!
Bytes corrupted: 4.23 MB
Corruption rate: 9.26%

Time elapsed: 2.3 seconds
Corrupted file saved to: output.mp4
```

## Technical Details
### Corruption Techniques
The tool randomly applies one of five corruption techniques to each affected byte:
1. **Bit flip**: Flips a random bit in the byte
2. **Random value**: Replaces with a completely random byte
3. **Bit shift**: Shifts bits left by a random amount
4. **Inversion**: Inverts all bits (~byte)
5. **Noise addition**: Adds random noise

## Tips
- Start with low corruption probabilities (0.0001-0.001%) for subtle effects
- Higher probabilities (>1%) may cause severe playback issues or crashes
- Use the seed parameter to reproduce the same corruption pattern
- Always keep a backup of your original file
- Test the corrupted video in multiple players for compatibility

## License
This project is open source. Use responsibly and only on content you own or have permission to modify.

## Warning
This tool is intended for artistic and educational purposes. Always maintain backups of your original files. The developer is not responsible for any data loss or unintended consequences of using this tool.