import {
  ImageMagick,
  initializeImageMagickx64,
  MagickFormat,
} from "npm:@imagemagick/magick-wasm@0.0.47";

const wasmSpecifier = "npm:@imagemagick/magick-wasm@0.0.47/x64/magick.wasm";
const wasmBytes = await Deno.readFile(new URL(import.meta.resolve(wasmSpecifier)));
await initializeImageMagickx64(wasmBytes);

// Minimal real JPEG fixture (1x1) keeps this smoke test network-free and deterministic.
const fixture = Uint8Array.from(atob(
  "/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAP//////////////////////////////////////////////////////////////////////////////////////2wBDAf//////////////////////////////////////////////////////////////////////////////////////wAARCAABAAEDASIAAhEBAxEB/8QAFQABAQAAAAAAAAAAAAAAAAAAAAX/xAAUEAEAAAAAAAAAAAAAAAAAAAAA/9oADAMBAAIQAxAAAAH/AP/EABQQAQAAAAAAAAAAAAAAAAAAABD/2gAIAQEAAQUCqf/EABQRAQAAAAAAAAAAAAAAAAAAABD/2gAIAQMBAT8Bqf/EABQRAQAAAAAAAAAAAAAAAAAAABD/2gAIAQIBAT8Bqf/EABQQAQAAAAAAAAAAAAAAAAAAABD/2gAIAQEABj8Cqf/Z",
), c => c.charCodeAt(0));

const output = await ImageMagick.read(fixture, async (image) => {
  image.resize(32, 32);
  return image.write(MagickFormat.Jpeg, (data) => Uint8Array.from(data));
});

if (output.byteLength <= 0) throw new Error("ImageMagick produced empty JPEG output.");
await ImageMagick.read(output, async (decoded) => {
  if (decoded.width !== 32 || decoded.height !== 32) {
    throw new Error(`ImageMagick decoded unexpected JPEG dimensions: ${decoded.width}x${decoded.height}.`);
  }
  console.log(`ImageMagick WASM smoke test passed: ${decoded.width}x${decoded.height}, ${output.byteLength} bytes.`);
});
