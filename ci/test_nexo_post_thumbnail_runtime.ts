import {
  ImageMagick,
  initializeImageMagickx64,
  MagickColor,
  MagickFormat,
} from "npm:@imagemagick/magick-wasm@0.0.47";

const wasmSpecifier = "npm:@imagemagick/magick-wasm@0.0.47/x64/magick.wasm";
const wasmBytes = await Deno.readFile(
  new URL(import.meta.resolve(wasmSpecifier)),
);
await initializeImageMagickx64(wasmBytes);

const output = await ImageMagick.read(
  new MagickColor("red"),
  64,
  32,
  async (image) => {
    image.resize(32, 32);
    const bytes = await new Promise<Uint8Array>((resolve) => {
      image.write(MagickFormat.Jpeg, (data) => resolve(new Uint8Array(data)));
    });
    if (bytes.byteLength <= 0) {
      throw new Error("ImageMagick produced empty JPEG output.");
    }
    return bytes;
  },
);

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
