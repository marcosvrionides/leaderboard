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
f.append(f"[{prev}]format=yuv420p[v]")
subprocess.run([FF, "-hide_banner", "-loglevel", "error", "-y", *args, "-filter_complex", ";".join(f), "-map", "[v]",
                "-r", "30", "-c:v", "libx264", "-crf", "18", "-preset", "slow", "-movflags", "+faststart", out], check=True)
print("built", out)
