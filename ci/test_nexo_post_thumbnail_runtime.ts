import {
  ImageMagick,
  initializeImageMagickx64,
  MagickColor,
  MagickFormat,
  MagickImage,
} from "npm:@imagemagick/magick-wasm@0.0.47";

const wasmSpecifier = "npm:@imagemagick/magick-wasm@0.0.47/x64/magick.wasm";
const wasmBytes = await Deno.readFile(
  new URL(import.meta.resolve(wasmSpecifier)),
);
await initializeImageMagickx64(wasmBytes);

const source = MagickImage.create(new MagickColor("red"), 64, 32);
const output = await (async () => {
  try {
    return await source.write(MagickFormat.Png, async (data) => {
      const input = Uint8Array.from(data);
      return await ImageMagick.read(input, async (image) => {
        image.resize(32, 32);
        const bytes = await new Promise<Uint8Array>((resolve) => {
          image.write(MagickFormat.Jpeg, (data) => resolve(Uint8Array.from(data)));
        });
        if (bytes.byteLength <= 0) {
          throw new Error("ImageMagick produced empty JPEG output.");
        }
        return bytes;
      });
    });
  } finally {
    source.dispose();
  }
})();

await ImageMagick.read(output, async (decoded) => {
  if (decoded.width !== 32 || decoded.height !== 32) {
    throw new Error(
      `ImageMagick decoded unexpected JPEG dimensions: ${decoded.width}x${decoded.height}.`,
    );
  }
  console.log(
    `ImageMagick WASM smoke test passed: ${decoded.width}x${decoded.height}, ${output.byteLength} bytes.`,
  );
});
