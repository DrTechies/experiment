# Rocky movie: 20 minutes, ten 2-minute chapters

1 House · 2 Long walk · 3 Flight school · 4 Rock Bed · 5 Birthday · 6 Soggy · 7 Visitors · 8 Mountain · 9 Where Rocky came from (the user's dinosaur story) · 10 Memory lanterns

- Script: `../src/gametest/java/test/RockTest.java` (one method per chapter).
- Workflow: `.github/workflows/rocky-movie.yml` on branch `rocky-movie`. Each chapter commits `chapterNN.mp4` here when filmed; the last job makes `rocky-full.mp4`.
- Redo only some chapters: `gh workflow run` is limited to the default branch, so edit the default list in the matrix line, e.g. `'[3,7]'`, and push.
- To continue later: see which `chapterNN.mp4` files exist, film only the missing ones, then stitch.
