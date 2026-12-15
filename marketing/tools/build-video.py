# Builds the vertical promo video from the recorded walkthrough and layers.
import json, subprocess, sys, imageio_ffmpeg
FF = imageio_ffmpeg.get_ffmpeg_exe()
out = sys.argv[1]
m = json.load(open("video-raw/marks.json"))
L = "video-layers/"
run = lambda args: subprocess.run([FF, "-hide_banner", "-loglevel", "error", "-y", *args], check=True)

# 1. Recorded frames -> constant 30 fps clip.
run(["-f", "concat", "-safe", "0", "-i", "video-raw/frames.txt", "-vf", "fps=30,scale=620:1056:flags=lanczos",
     "-c:v", "libx264", "-crf", "14", "-pix_fmt", "yuv420p", "video-raw/screen.mp4"])

end = m["end"] - 0.2
total = end + 3.2
caps = [(0, m["add"]), (m["add"], m["updated"]), (m["updated"], m["feed"]), (m["feed"], end)]
inputs = ["-loop", "1", "-t", str(total), "-i", L + "vid-bg.png", "-i", "video-raw/screen.mp4",
          "-loop", "1", "-t", str(total), "-i", L + "vid-bezel.png"]
for i in range(4):
    inputs += ["-loop", "1", "-t", str(total), "-i", L + f"vid-cap-{i + 1}.png"]
inputs += ["-loop", "1", "-t", str(total), "-i", L + "vid-end.png"]
f = ["[1:v]tpad=stop_mode=clone:stop_duration=5[scr]", "[0:v][scr]overlay=230:770:shortest=0[a0]", "[a0][2:v]overlay=0:0[b0]"]
prev = "b0"
for i, (s, e) in enumerate(caps):
    fi = 3 + i
    fo = max(s, e - 0.25)
    f.append(f"[{fi}:v]format=rgba,fade=in:st={s:.2f}:d=0.25:alpha=1,fade=out:st={fo:.2f}:d=0.25:alpha=1[c{i}]")
    f.append(f"[{prev}][c{i}]overlay=0:0[o{i}]")
    prev = f"o{i}"
f.append(f"[7:v]format=rgba,fade=in:st={end:.2f}:d=0.4:alpha=1[endc]")
f.append(f"[{prev}][endc]overlay=0:0,scale=out_range=tv:out_color_matrix=bt709,format=yuv420p,setsar=1[v]")
# Standard H.264 (limited range, BT.709) plus a silent audio track, so phones and apps open it.
inputs += ["-f", "lavfi", "-i", "anullsrc=channel_layout=stereo:sample_rate=44100"]
run([*inputs, "-filter_complex", ";".join(f), "-map", "[v]", "-map", "8:a", "-t", f"{total:.2f}", "-r", "30",
     "-c:v", "libx264", "-crf", "18", "-preset", "slow", "-profile:v", "high", "-level:v", "4.1",
     "-x264-params", "colorprim=bt709:transfer=bt709:colormatrix=bt709",
     "-c:a", "aac", "-b:a", "128k", "-movflags", "+faststart", out])
print("built", out, f"{total:.1f}s")
