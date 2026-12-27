import {
  initializeImageMagick,
  MagickColor,
  MagickFormat,
  MagickImage,
} from "npm:@imagemagick/magick-wasm@0.0.47";

const wasmSpecifier = "npm:@imagemagick/magick-wasm@0.0.47";
const wasmBytes = await Deno.readFile(
  new URL("magick.wasm", import.meta.resolve(wasmSpecifier)),
);
await initializeImageMagick(wasmBytes);

const image = MagickImage.create(new MagickColor("red"), 64, 32);
try {
  image.resize(32, 32);
  const output = await new Promise<Uint8Array>((resolve) => {
    image.write(MagickFormat.Jpeg, (data) => resolve(new Uint8Array(data)));
  });
  if (output.byteLength <= 0) {
    throw new Error("ImageMagick produced empty JPEG output.");
  }
  const decoded = await MagickImage.create(output);
  try {
    if (decoded.width <= 0 || decoded.height <= 0) {
      throw new Error("ImageMagick decoded invalid JPEG dimensions.");
    }
    console.log(`ImageMagick WASM smoke test passed: ${decoded.width}x${decoded.height}, ${output.byteLength} bytes.`);
  } finally {
    decoded.dispose();
  }
} finally {
  image.dispose();
}
