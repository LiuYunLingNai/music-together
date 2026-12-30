// Same marker as Folia parserCore. Android already supplies parsed lyric data.
export const isInterludeLine = (line: { fullText: string }) =>
  line.fullText === "......";
export const finalizeParsedLyricLines = <T>(lines: T) => lines;
export const parseLyricsByFormat = () => ({ lines: [] });
