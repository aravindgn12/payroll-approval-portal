import { csvField } from "./Searchbar";

test("quotes CSV fields and escapes embedded quotes", () => {
  expect(csvField('Demo, "A"')).toBe('"Demo, ""A"""');
});

test("exports formula-like values as text", () => {
  expect(csvField(" =1+1")).toBe("\"' =1+1\"");
});
