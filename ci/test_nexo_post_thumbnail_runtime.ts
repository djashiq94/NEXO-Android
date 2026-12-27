import {
  initializeImageMagick,
  ImageMagick,
  MagickColor,
  MagickFormat,
} from "npm:@imagemagick/magick-wasm@0.0.47";

const wasmSpecifier = "npm:@imagemagick/magick-wasm@0.0.47";
const wasmBytes = await Deno.readFile(
  new URL("magick.wasm", import.meta.resolve(wasmSpecifier)),
);
await initializeImageMagick(wasmBytes);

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
  if (decoded.width <= 0 || decoded.height <= 0) {
    throw new Error("ImageMagick decoded invalid JPEG dimensions.");
  }
  console.log(
    `ImageMagick WASM smoke test passed: ${decoded.width}x${decoded.height}, ${output.byteLength} bytes.`,
  );
});
