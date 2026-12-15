# A 12-second vertical teaser from the story frames, with slow zooms and crossfades.
import subprocess, sys, imageio_ffmpeg
FF = imageio_ffmpeg.get_ffmpeg_exe()
out = sys.argv[1]
slides = ["media-out/story-1-who-is-best.png", "media-out/story-2-feed.png", "media-out/story-3-add-game.png", "video-layers/vid-end.png"]
D, X = 3.4, 0.5  # seconds per slide, crossfade
args = []
for s in slides:
    args += ["-i", s]
f = []
n = int(D * 30)
for i in range(len(slides)):
    f.append(f"[{i}:v]scale=2160:3840,zoompan=z='1+0.05*on/{n}':x='iw/2-(iw/zoom/2)':y='ih/2-(ih/zoom/2)':d={n}:s=1080x1920:fps=30,setsar=1[s{i}]")
prev, t = "s0", D - X
for i in range(1, len(slides)):
    f.append(f"[{prev}][s{i}]xfade=transition=fade:duration={X}:offset={t:.2f}[x{i}]")
    prev, t = f"x{i}", t + D - X
f.append(f"[{prev}]scale=out_range=tv:out_color_matrix=bt709,format=yuv420p,setsar=1[v]")
# Standard H.264 (limited range, BT.709) plus a silent audio track, so phones and apps open it.
args += ["-f", "lavfi", "-i", "anullsrc=channel_layout=stereo:sample_rate=44100"]
subprocess.run([FF, "-hide_banner", "-loglevel", "error", "-y", *args, "-filter_complex", ";".join(f), "-map", "[v]",
                "-map", f"{len(slides)}:a", "-shortest", "-r", "30", "-c:v", "libx264", "-crf", "18", "-preset", "slow",
                "-profile:v", "high", "-level:v", "4.1", "-x264-params", "colorprim=bt709:transfer=bt709:colormatrix=bt709",
                "-c:a", "aac", "-b:a", "128k", "-movflags", "+faststart", out], check=True)
print("built", out)
