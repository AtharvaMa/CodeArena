package com.example.codearena.services;

import org.springframework.stereotype.Service;

@Service
public class CodeWrapperService {

    public String wrapCode(String userCode, String driverCode, String language, String problemTitle) {
        String code = userCode != null ? userCode : "";

        // If no driver specified in database, fallback to built-in driver by title/language
        if (driverCode == null || driverCode.isBlank()) {
            driverCode = getDefaultDriver(language, problemTitle);
        }

        if (language.equalsIgnoreCase("JAVA")) {
            // Clean non-breaking spaces
            code = code.replace("\u00A0", " ");

            // Determine if {{USER_CODE}} is placed inside MyClass or outside
            boolean isInsideClass = false;
            int placeholderIdx = driverCode.indexOf("{{USER_CODE}}");
            if (placeholderIdx != -1) {
                String afterPlaceholder = driverCode.substring(placeholderIdx + "{{USER_CODE}}".length()).trim();
                if (afterPlaceholder.contains("}")) {
                    isInsideClass = true;
                }
            }

            if (isInsideClass) {
                // When injected inside MyClass, Solution MUST be static so static main can instantiate it
                code = code.replaceAll("public\\s+static\\s+class\\s+Solution", "static class Solution");
                code = code.replaceAll("public\\s+class\\s+Solution", "static class Solution");
                code = code.replaceAll("(?<!static\\s+)class\\s+Solution", "static class Solution");

                // If user defined class ListNode in their editor code, remove it or ensure it's static
                if (code.contains("class ListNode") && driverCode.contains("class ListNode")) {
                    // Driver already has static class ListNode, remove user's duplicate ListNode block
                    code = code.replaceAll("(?s)(?:public\\s+|static\\s+)?class\\s+ListNode\\s*\\{[^}]*\\}", "");
                }
            } else {
                // When injected outside MyClass at top level, Solution must be package-private (no static, no public)
                code = code.replaceAll("public\\s+static\\s+class\\s+Solution", "class Solution");
                code = code.replaceAll("static\\s+class\\s+Solution", "class Solution");
                code = code.replaceAll("public\\s+class\\s+Solution", "class Solution");

                // If user defined class ListNode in their code, remove driver's duplicate ListNode
                if (code.contains("class ListNode") && driverCode.contains("class ListNode")) {
                    driverCode = driverCode.replaceAll("(?s)//\\s*LISTNODE_DEF_START.*?//\\s*LISTNODE_DEF_END", "");
                }
            }
        } else if (language.equalsIgnoreCase("PYTHON")) {
            if (code.contains("class ListNode") && driverCode.contains("class ListNode")) {
                driverCode = driverCode.replaceAll("(?s)#\\s*LISTNODE_DEF_START.*?#\\s*LISTNODE_DEF_END", "");
            }
        }

        if (driverCode.contains("{{USER_CODE}}")) {
            return driverCode.replace("{{USER_CODE}}", code);
        } else {
            return driverCode + "\n" + code;
        }
    }

    public String getDefaultDriver(String language, String problemTitle) {
        String lang = language.toUpperCase().trim();
        String title = problemTitle != null ? problemTitle.toLowerCase().trim() : "";

        if (title.contains("swap node")) {
            return getSwapNodesDriver(lang);
        } else if (title.contains("graph") || title.contains("path")) {
            return getGraphDriver(lang);
        } else {
            return getTwoSumDriver(lang);
        }
    }

    public String getDefaultBoilerplate(String language, String problemTitle) {
        String lang = language.toUpperCase().trim();
        String title = problemTitle != null ? problemTitle.toLowerCase().trim() : "";

        if (title.contains("swap node")) {
            return switch (lang) {
                case "JAVA" -> """
/**
 * Definition for singly-linked list.
 * public class ListNode {
 *     int val;
 *     ListNode next;
 *     ListNode() {}
 *     ListNode(int val) { this.val = val; }
 *     ListNode(int val, ListNode next) { this.val = val; this.next = next; }
 * }
 */
class Solution {
    public ListNode swapPairs(ListNode head) {
        // Write your solution here
        return head;
    }
}""";
                case "PYTHON" -> """
# Definition for singly-linked list.
# class ListNode:
#     def __init__(self, val=0, next=None):
#         self.val = val
#         self.next = next
class Solution:
    def swapPairs(self, head):
        # Write your solution here
        return head""";
                case "CPP" -> """
/**
 * Definition for singly-linked list.
 * struct ListNode {
 *     int val;
 *     ListNode *next;
 *     ListNode() : val(0), next(nullptr) {}
 *     ListNode(int x) : val(x), next(nullptr) {}
 *     ListNode(int x, ListNode *next) : val(x), next(next) {}
 * };
 */
class Solution {
public:
    ListNode* swapPairs(ListNode* head) {
        // Write your solution here
        return head;
    }
};""";
                default -> "";
            };
        } else if (title.contains("graph") || title.contains("path")) {
            return switch (lang) {
                case "JAVA" -> """
class Solution {
    public boolean validPath(int n, int[][] edges, int source, int destination) {
        // Write your solution here
        return false;
    }
}""";
                case "PYTHON" -> """
class Solution:
    def validPath(self, n, edges, source, destination):
        # Write your solution here
        return False""";
                case "CPP" -> """
class Solution {
public:
    bool validPath(int n, vector<vector<int>>& edges, int source, int destination) {
        // Write your solution here
        return false;
    }
};""";
                default -> "";
            };
        } else {
            return switch (lang) {
                case "JAVA" -> """
class Solution {
    public int[] twoSum(int[] nums, int target) {
        // Write your solution here
        return new int[]{};
    }
}""";
                case "PYTHON" -> """
class Solution:
    def twoSum(self, nums, target):
        # Write your solution here
        return []""";
                case "CPP" -> """
class Solution {
public:
    vector<int> twoSum(vector<int>& nums, int target) {
        // Write your solution here
        return {};
    }
};""";
                default -> "";
            };
        }
    }

    private String getTwoSumDriver(String lang) {
        return switch (lang) {
            case "JAVA" -> """
import java.util.*;

public class MyClass {
    public static void main(String[] args) {
        try {
            Scanner sc = new Scanner(System.in);
            if (!sc.hasNextLine()) {
                System.out.print("Execution Error: No input provided");
                return;
            }
            String arrStr = sc.nextLine().trim();
            arrStr = arrStr.replace("[", "").replace("]", "").replace(" ", "");
            String[] parts = arrStr.split(",");
            int[] nums = new int[parts.length];
            for (int i = 0; i < parts.length; i++) {
                if (!parts[i].isEmpty()) nums[i] = Integer.parseInt(parts[i]);
            }
            int target = sc.nextInt();
            Solution sol = new Solution();
            int[] res = sol.twoSum(nums, target);
            System.out.print("[" + res[0] + "," + res[1] + "]");
        } catch (Exception e) {
            System.out.print("Execution Error: " + e.getMessage());
        }
    }

    {{USER_CODE}}
}
""";
            case "PYTHON" -> """
import sys

{{USER_CODE}}

if __name__ == '__main__':
    try:
        input_data = sys.stdin.read().split()
        if len(input_data) >= 2:
            arr_str = input_data[0].replace('[', '').replace(']', '').replace(' ', '')
            nums = [int(x) for x in arr_str.split(',') if x]
            target = int(input_data[1])
            sol = Solution()
            res = sol.twoSum(nums, target)
            print(f'[{res[0]},{res[1]}]', end='')
    except Exception as e:
        print('Execution Error:', e)
""";
            case "CPP" -> """
#include <iostream>
#include <vector>
#include <string>
using namespace std;

{{USER_CODE}}

int main() {
    string arrStr;
    if (!(cin >> arrStr)) return 0;
    vector<int> nums;
    string temp = "";
    for (char c : arrStr) {
        if (isdigit(c) || c == '-') {
            temp += c;
        } else if (c == ',' || c == ']') {
            if (!temp.empty()) {
                nums.push_back(stoi(temp));
                temp = "";
            }
        }
    }
    int target;
    cin >> target;
    Solution sol;
    vector<int> res = sol.twoSum(nums, target);
    if (res.size() >= 2) cout << "[" << res[0] << "," << res[1] << "]";
    else cout << "[]";
    return 0;
}
""";
            default -> "{{USER_CODE}}";
        };
    }

    private String getSwapNodesDriver(String lang) {
        return switch (lang) {
            case "JAVA" -> """
import java.util.*;

public class MyClass {
    static class ListNode {
        int val;
        ListNode next;
        ListNode() {}
        ListNode(int val) { this.val = val; }
        ListNode(int val, ListNode next) { this.val = val; this.next = next; }
    }

    public static void main(String[] args) {
        try {
            Scanner sc = new Scanner(System.in);
            if (!sc.hasNextLine()) {
                System.out.print("[]");
                return;
            }
            String line = sc.nextLine().trim();
            line = line.replace("[", "").replace("]", "").replace(" ", "");
            if (line.isEmpty()) {
                System.out.print("[]");
                return;
            }
            String[] parts = line.split(",");
            ListNode dummy = new ListNode(0);
            ListNode curr = dummy;
            for (String p : parts) {
                if (!p.trim().isEmpty()) {
                    curr.next = new ListNode(Integer.parseInt(p.trim()));
                    curr = curr.next;
                }
            }
            Solution sol = new Solution();
            ListNode res = sol.swapPairs(dummy.next);
            StringBuilder sb = new StringBuilder("[");
            boolean first = true;
            while (res != null) {
                if (!first) sb.append(",");
                sb.append(res.val);
                first = false;
                res = res.next;
            }
            sb.append("]");
            System.out.print(sb.toString());
        } catch (Exception e) {
            System.out.print("Execution Error: " + e.getMessage());
        }
    }

    {{USER_CODE}}
}
""";
            case "PYTHON" -> """
import sys

# LISTNODE_DEF_START
class ListNode:
    def __init__(self, val=0, next=None):
        self.val = val
        self.next = next
# LISTNODE_DEF_END

{{USER_CODE}}

if __name__ == '__main__':
    try:
        raw = sys.stdin.read().strip()
        raw = raw.replace('[', '').replace(']', '').replace(' ', '')
        if not raw:
            print('[]', end='')
            sys.exit(0)
        parts = [int(x) for x in raw.split(',') if x]
        dummy = ListNode(0)
        curr = dummy
        for v in parts:
            curr.next = ListNode(v)
            curr = curr.next
        sol = Solution()
        res = sol.swapPairs(dummy.next)
        out = []
        while res:
            out.append(str(res.val))
            res = res.next
        print('[' + ','.join(out) + ']', end='')
    except Exception as e:
        print('Execution Error:', e)
""";
            case "CPP" -> """
#include <iostream>
#include <vector>
#include <string>
using namespace std;

struct ListNode {
    int val;
    ListNode *next;
    ListNode() : val(0), next(nullptr) {}
    ListNode(int x) : val(x), next(nullptr) {}
    ListNode(int x, ListNode *next) : val(x), next(next) {}
};

{{USER_CODE}}

int main() {
    string line;
    if (!(cin >> line)) {
        cout << "[]";
        return 0;
    }
    vector<int> nums;
    string temp = "";
    for (char c : line) {
        if (isdigit(c) || c == '-') {
            temp += c;
        } else if (c == ',' || c == ']') {
            if (!temp.empty()) {
                nums.push_back(stoi(temp));
                temp = "";
            }
        }
    }
    ListNode dummy(0);
    ListNode* curr = &dummy;
    for (int v : nums) {
        curr->next = new ListNode(v);
        curr = curr->next;
    }
    Solution sol;
    ListNode* res = sol.swapPairs(dummy.next);
    cout << "[";
    bool first = true;
    while (res) {
        if (!first) cout << ",";
        cout << res->val;
        first = false;
        res = res->next;
    }
    cout << "]";
    return 0;
}
""";
            default -> "{{USER_CODE}}";
        };
    }

    private String getGraphDriver(String lang) {
        return switch (lang) {
            case "JAVA" -> """
import java.util.*;

public class MyClass {
    public static void main(String[] args) {
        try {
            Scanner sc = new Scanner(System.in);
            if (!sc.hasNextLine()) return;
            int n = Integer.parseInt(sc.nextLine().trim());
            String edgesStr = sc.nextLine().trim();
            List<int[]> edgeList = new ArrayList<>();
            edgesStr = edgesStr.replace("[", "").replace("]", "").replace(" ", "");
            if (!edgesStr.isEmpty()) {
                String[] parts = edgesStr.split(",");
                for (int i = 0; i + 1 < parts.length; i += 2) {
                    if (!parts[i].isEmpty() && !parts[i+1].isEmpty()) {
                        edgeList.add(new int[]{Integer.parseInt(parts[i].trim()), Integer.parseInt(parts[i+1].trim())});
                    }
                }
            }
            int[][] edges = edgeList.toArray(new int[0][]);
            String[] srcDst = sc.nextLine().trim().split("\\\\s+");
            int source = Integer.parseInt(srcDst[0].trim());
            int destination = Integer.parseInt(srcDst[1].trim());

            Solution sol = new Solution();
            boolean res = sol.validPath(n, edges, source, destination);
            System.out.print(res ? "true" : "false");
        } catch (Exception e) {
            System.out.print("Execution Error: " + e.getMessage());
        }
    }

    {{USER_CODE}}
}
""";
            case "PYTHON" -> """
import sys

{{USER_CODE}}

if __name__ == '__main__':
    try:
        lines = [line.strip() for line in sys.stdin.read().strip().split('\\n') if line.strip()]
        if len(lines) >= 3:
            n = int(lines[0])
            edges_str = lines[1].replace('[', '').replace(']', '').replace(' ', '')
            edges = []
            if edges_str:
                parts = [int(x) for x in edges_str.split(',') if x]
                for i in range(0, len(parts), 2):
                    edges.append([parts[i], parts[i+1]])
            src_dst = lines[2].split()
            source = int(src_dst[0])
            destination = int(src_dst[1])
            sol = Solution()
            res = sol.validPath(n, edges, source, destination)
            print('true' if res else 'false', end='')
    except Exception as e:
        print('Execution Error:', e)
""";
            case "CPP" -> """
#include <iostream>
#include <vector>
#include <string>
using namespace std;

{{USER_CODE}}

int main() {
    int n;
    if (!(cin >> n)) return 0;
    string edgesStr;
    cin >> edgesStr;
    vector<vector<int>> edges;
    vector<int> nums;
    string temp = "";
    for (char c : edgesStr) {
        if (isdigit(c) || c == '-') {
            temp += c;
        } else if (c == ',' || c == ']') {
            if (!temp.empty()) {
                nums.push_back(stoi(temp));
                temp = "";
            }
        }
    }
    for (size_t i = 0; i + 1 < nums.size(); i += 2) {
        edges.push_back({nums[i], nums[i+1]});
    }
    int source, destination;
    cin >> source >> destination;
    Solution sol;
    bool res = sol.validPath(n, edges, source, destination);
    cout << (res ? "true" : "false");
    return 0;
}
""";
            default -> "{{USER_CODE}}";
        };
    }
}
