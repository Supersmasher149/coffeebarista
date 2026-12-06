# Publishing the wiki

## Publish approved pages

From the main CoffeeBarista checkout, clone the GitHub wiki into a separate directory and copy the Markdown pages, including Home and the sidebar.

```sh
git clone https://github.com/Supersmasher149/coffeebarista.wiki.git ../coffeebarista-wiki
cp wiki/*.md ../coffeebarista-wiki/
```

In the copies, replace any image URL beginning with `../src/` with the matching raw file URL on the main repository's `master` branch, beginning with `https://raw.githubusercontent.com/Supersmasher149/coffeebarista/master/src/`. That lets the separate wiki repository display the existing art. Keep the page links as they are.

Review the copied pages, then commit and push in the wiki checkout.

```sh
cd ../coffeebarista-wiki
git add -- *.md
git diff --cached
git commit -m "Update CoffeeBarista wiki"
git push
```
