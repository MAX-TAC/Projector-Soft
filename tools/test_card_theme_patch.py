"""Reject changed OEM entry-animation anchors rather than patching an unknown method."""
import unittest
from patch_8054_mainsettings import activity_cards

STOCK = '''.method protected onCreate(Landroid/os/Bundle;)V
    .locals 3
    invoke-super {p0, p1}, Landroidx/fragment/app/FragmentActivity;->onCreate(Landroid/os/Bundle;)V
    const/high16 v0, 0x10b0000
    const v2, 0x10b0001
    invoke-virtual {p0, v0, v2}, Landroidx/fragment/app/FragmentTransaction;->setCustomAnimations(II)Landroidx/fragment/app/FragmentTransaction;
    return-void
.end method'''


class CardHookTest(unittest.TestCase):
    def test_unknown_or_duplicated_vendor_anchor_is_rejected(self):
        for changed in (STOCK.replace('0x10b0000', '0x10b0002'),
                        STOCK.replace('    const v2, 0x10b0001', ''),
                        STOCK.replace('    const/high16 v0, 0x10b0000',
                                      '    const/high16 v0, 0x10b0000\n    const/high16 v0, 0x10b0000')):
            with self.assertRaises(ValueError):
                activity_cards(changed)

    def test_hook_is_single_and_preserves_the_stock_host_transaction(self):
        patched = activity_cards(STOCK)
        self.assertEqual(patched.count('NativeOverlayWindow;->apply'), 1)
        self.assertEqual(patched.count('invoke-super'), 1)
        self.assertIn('FragmentTransaction;->setCustomAnimations(II)', patched)
        self.assertEqual(patched.count('return-void'), 1)
        self.assertNotIn('put', patched)
        with self.assertRaises(ValueError):
            activity_cards(patched)


if __name__ == '__main__':
    unittest.main()
