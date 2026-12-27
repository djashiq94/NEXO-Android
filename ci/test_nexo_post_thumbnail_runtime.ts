import {
  ImageMagick,
  initializeImageMagickx64,
  MagickFormat,
} from "npm:@imagemagick/magick-wasm@0.0.47";

const wasmSpecifier = "npm:@imagemagick/magick-wasm@0.0.47/x64/magick.wasm";
const wasmBytes = await Deno.readFile(new URL(import.meta.resolve(wasmSpecifier)));
await initializeImageMagickx64(wasmBytes);

const sourcePng = await ImageMagick.read(new Uint8Array([137,80,78,71,13,10,26,10]), async () => {
  throw new Error("unreachable");
}).catch(() => null);
if (sourcePng !== null) throw new Error("Invalid PNG unexpectedly decoded.");

const output = await ImageMagick.read(
  new Uint8Array(await Deno.readFile(new URL("https://raw.githubusercontent.com/dlemstra/magick-wasm/main/tests/assets/format.jpg"))),
  async (image) => {
    image.resize(32, 32);
    return image.write(MagickFormat.Jpeg, (data) => Uint8Array.from(data));
  },
);

if (output.byteLength <= 0) throw new Error("ImageMagick produced empty JPEG output.");
await ImageMagick.read(output, async (decoded) => {
  if (decoded.width !== 32 || decoded.height !== 32) {
    throw new Error(`ImageMagick decoded unexpected JPEG dimensions: ${decoded.width}x${decoded.height}.`);
  }
  console.log(`ImageMagick WASM smoke test passed: ${decoded.width}x${decoded.height}, ${output.byteLength} bytes.`);
});
