# Design system

The interface is quiet so a merchant's own name and colors can sit on top of it. Bordeaux `#46252F` and midnight `#14283F` are used in the temporary emblem only.

| Token | Hex | Use |
| --- | --- | --- |
| pine | `#183D35` | Primary actions, stamps |
| pine-dark | `#102B25` | Dark surfaces |
| sage | `#7E948D` | Quiet labels |
| mist | `#E9EFEC` | Borders and skeletons |
| paper | `#F7F9F8` | Page background |
| ink | `#111715` | Text |
| muted | `#4F605B` | Secondary text |

Headings use Manrope. Interface text uses Inter. Both are loaded from Google Fonts on the web. The mobile app uses the platform font with the same colors, because the font files are not bundled.

Shared components are in `packages/ui`: button, field, card, badge, empty, error, success, skeleton, theme toggle, and the temporary mark. The mark is labeled in source as a placeholder. Replace `assets/branding/emblem-placeholder.svg` with the approved file. Do not redraw that file.

Light and dark follow the `dark` class on the document, or the phone theme toggle. Dashboards collapse the navigation on a narrow screen.

Wallet previews say they are approximations. Native cards are rendered by Apple and Google.

Loading uses skeletons. Empty lists explain the next action. Failures show the API message and, where a reload exists, a retry. Successful saves say what changed.

Do not add decorative gradients. Do not invent testimonials or usage statistics.
