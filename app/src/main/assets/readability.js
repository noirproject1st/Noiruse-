(function() {
  try {
    var UNLIKELY = /banner|breadcrumbs|combx|comment|community|cover-wrap|disqus|extra|footer|gdpr|header|legends|menu|related|remark|replies|rss|shoutbox|sidebar|skyscraper|social|sponsor|supplemental|ad-break|agegate|pagination|pager|popup|yom-remote|cookie|newsletter|nav|aside/i;
    var LIKELY = /and|article|body|column|content|main|shadow|story|post|entry/i;
    var NEGATIVE = /hidden|hid|banner|combx|comment|com-|contact|foot|footer|footnote|gdpr|masthead|media|meta|outbrain|promo|related|scroll|share|shoutbox|sidebar|skyscraper|sponsor|shopping|tags|tool|widget|cookie|nav/i;
    var POSITIVE = /article|body|content|entry|hentry|h-entry|main|page|pagination|post|text|blog|story/i;

    function getText(el) {
      return ((el && (el.innerText || el.textContent)) || '').replace(/\s+/g, ' ').trim();
    }

    function scoreNode(node) {
      var score = 0;
      var tag = (node.tagName || '').toLowerCase();
      if (tag === 'article') score += 30;
      else if (tag === 'main') score += 25;
      else if (tag === 'section' || tag === 'div') score += 5;
      var cls = (node.className || '') + ' ' + (node.id || '');
      if (typeof cls === 'string') {
        if (POSITIVE.test(cls)) score += 25;
        if (NEGATIVE.test(cls)) score -= 25;
        if (UNLIKELY.test(cls)) score -= 20;
        if (LIKELY.test(cls)) score += 10;
      }
      var paragraphs = node.querySelectorAll('p');
      for (var i = 0; i < paragraphs.length; i++) {
        var len = getText(paragraphs[i]).length;
        if (len >= 40) {
          score += 3 + Math.min(Math.floor(len / 100), 6);
        }
      }
      return score;
    }

    var bestNode = document.querySelector('article') || document.querySelector('main') || document.querySelector('[role="main"]');
    var bestScore = bestNode ? scoreNode(bestNode) : -999;

    var candidates = document.querySelectorAll('article, main, section, div');
    for (var i = 0; i < candidates.length && i < 400; i++) {
      var c = candidates[i];
      var s = scoreNode(c);
      if (s > bestScore) {
        bestScore = s;
        bestNode = c;
      }
    }
    var root = bestNode || document.body;
    if (!root) {
      return JSON.stringify({ title: document.title || '', byline: '', siteName: location.hostname || '', url: location.href || '', blocks: [] });
    }

    var blocks = [];
    var seen = {};
    var nodes = root.querySelectorAll('h1, h2, h3, p, blockquote, li');
    for (var j = 0; j < nodes.length && blocks.length < 220; j++) {
      var el = nodes[j];
      var tag = (el.tagName || '').toLowerCase();
      var skipParent = el.closest('nav, footer, aside, header, script, style, noscript, form, .ad, .ads, .advertisement, .cookie-banner, [aria-hidden="true"]');
      if (skipParent && skipParent !== root && tag !== 'h1') continue;
      var text = getText(el);
      if (!text) continue;
      if (tag === 'p' && text.length < 28) continue;
      if (tag === 'li' && text.length < 14) continue;
      if (seen[text]) continue;
      seen[text] = true;
      var kind = 'paragraph';
      if (tag === 'h1' || tag === 'h2' || tag === 'h3') kind = 'heading';
      else if (tag === 'blockquote') kind = 'quote';
      else if (tag === 'li') kind = 'list_item';
      blocks.push({ kind: kind, text: text.slice(0, 2400) });
    }

    var bylineEl = document.querySelector('meta[name="author"], [rel="author"], .author, .byline');
    var byline = bylineEl ? getText({ innerText: bylineEl.content || bylineEl.innerText || '' }).slice(0, 120) : '';
    var siteEl = document.querySelector('meta[property="og:site_name"]');
    var siteName = siteEl && siteEl.content ? siteEl.content.trim() : (location.hostname || '').replace(/^www\./, '');
    var h1 = root.querySelector('h1') || document.querySelector('h1');
    var title = getText({ innerText: (h1 && h1.innerText) ? h1.innerText : (document.title || '') });

    return JSON.stringify({
      title: title,
      byline: byline,
      siteName: siteName,
      url: location.href || '',
      blocks: blocks
    });
  } catch (e) {
    return JSON.stringify({ title: document.title || '', byline: '', siteName: '', url: location.href || '', blocks: [] });
  }
})();
